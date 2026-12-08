package zb.lobby;

import java.time.ZonedDateTime;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import zb.lobby.command.CommandModule;
import zb.lobby.effect.EffectModule;
import zb.lib.games.GameDirectory;
import zb.lobby.games.GameMenuModule;
import zb.lobby.games.GameNpcModule;
import zb.lobby.games.LocalPreviewRoute;
import zb.lib.games.LocalRoomGateway;
import zb.lib.storage.ZombiesData;
import zb.lobby.movement.LobbyJumpModule;
import zb.lobby.rules.LobbyRules;
import zb.lobby.scoreboard.LeaderboardModule;
import zb.lobby.scoreboard.ScoreboardModule;
import zb.lobby.settings.NightVisionModule;
import zb.lobby.settings.SettingsModule;
import zb.lib.settings.SettingsStore;
import zb.lobby.spawn.SpawnModule;
import zb.lib.stats.StatisticsModule;
import zb.lib.storage.LobbyDatabase;
import zb.lib.chat.SocialNetwork;
import zb.lobby.time.TimeModule;

/** Wires the lobby modules to Fabric's server lifecycle. */
public final class LobbyMod implements ModInitializer {
    private final TimeModule time = TimeModule.fromServerSettings();
    private final SpawnModule spawn = new SpawnModule();
    private final ScoreboardModule scoreboard = new ScoreboardModule();
    private final EffectModule effects = new EffectModule();
    private final GameDirectory directory = new GameDirectory();
    private final LobbyJumpModule jumps = new LobbyJumpModule();
    private LobbyDatabase database;
    private SettingsModule settings;
    private NightVisionModule nightVision;
    private LeaderboardModule leaderboard;
    private GameMenuModule games;
    private GameNpcModule npc;
    private LocalPreviewRoute previewRoute;
    private LocalRoomGateway rooms;
    private SocialNetwork social;
    private StatisticsModule statistics;
    private long settlementCheckpoint = -1;
    private boolean readingSettlements;
    private boolean running;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(this::start);
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ZonedDateTime now = time.now();
            spawn.updateSeason(server, now.getMonth());
            spawn.teleport(server, handler.getPlayer());
            LobbyRules.lockFood(handler.getPlayer());
            settings.join(handler.getPlayer());
            refreshScoreboard(server, now);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var player = handler.getPlayer().getUuid();
            jumps.clear(handler.getPlayer());
            nightVision.clear(handler.getPlayer());
            settings.disconnect(player);
            leaderboard.disconnect(player);
            games.disconnect(player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) {
                spawn.teleport(newPlayer.getWorld().getServer(), newPlayer);
                leaderboard.disconnect(newPlayer.getUuid());
            }
            jumps.clear(newPlayer);
            LobbyRules.lockFood(newPlayer);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(this::stop);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                new CommandModule(spawn, () -> settings, () -> leaderboard).register(dispatcher));
    }

    private void start(MinecraftServer server) {
        LobbyRules.apply(server);
        try {
            database = ZombiesData.openLobby(server.getRunDirectory());
        } catch (java.io.IOException | java.sql.SQLException failure) {
            throw new IllegalStateException("Could not initialize the Zombies data folder", failure);
        }
        SettingsStore preferences = new SettingsStore(database);
        settings = new SettingsModule(server, preferences);
        nightVision = new NightVisionModule(id -> settings.preferences(id).nightVision());
        statistics = new StatisticsModule(database, match -> server.execute(() -> {
            if (running) {
                leaderboard.settlementChanged(match);
                games.settlementChanged(match);
            }
        }));
        leaderboard = new LeaderboardModule(server, statistics);
        games = new GameMenuModule(server, directory, statistics);
        rooms = LocalRoomGateway.install(server, directory);
        social = new SocialNetwork(server, database, "Lobby", 1, rooms != null);
        if (rooms == null) previewRoute = LocalPreviewRoute.install(server, directory);
        npc = new GameNpcModule(games::openCatalog, directory::activePlayerCount);
        ZonedDateTime now = time.now();
        spawn.updateSeason(server, now.getMonth());
        scoreboard.start(server.getScoreboard(), now, server.getPlayerManager().getCurrentPlayerCount());
        npc.tick(server.getOverworld());
        running = true;
        FabricLoader.getInstance().getObjectShare().put(LobbyServices.KEY, new LobbyServices(statistics, directory, preferences, social.tab()));
    }

    private void tick(MinecraftServer server) {
        ZonedDateTime now = time.now();
        if (server.getTicks() % 20 == 0) {
            if (previewRoute != null) previewRoute.refresh();
            spawn.updateSeason(server, now.getMonth());
            refreshScoreboard(server, now);
            npc.tick(server.getOverworld());
            leaderboard.tick(server.getOverworld());
            games.tick();
            refreshExternalSettlements(server);
        }
        var players = server.getPlayerManager().getPlayerList();
        jumps.tick(players);
        nightVision.tick(players);
        effects.tick(server.getOverworld(), now.toLocalTime(), id -> settings.preferences(id).otherParticles());
    }

    private void stop(MinecraftServer server) {
        running = false;
        FabricLoader.getInstance().getObjectShare().remove(LobbyServices.KEY);
        previewRoute = null;
        if (rooms != null) rooms.close();
        rooms = null;
        settlementCheckpoint = -1;
        readingSettlements = false;
        directory.clear();
        server.getPlayerManager().getPlayerList().forEach(jumps::clear);
        if (nightVision != null) {
            server.getPlayerManager().getPlayerList().forEach(nightVision::clear);
        }
        if (npc != null) {
            npc.stop();
        }
        if (leaderboard != null) {
            leaderboard.stop();
        }
        effects.stop();
        scoreboard.stop(server.getScoreboard());
        spawn.reset();
        if (social != null) social.close();
        social = null;
        if (database != null) {
            database.close();
        }
    }

    private void refreshExternalSettlements(MinecraftServer server) {
        if (rooms == null || readingSettlements) return;
        readingSettlements = true;
        statistics.checkpoint().whenComplete((revision, failure) -> server.execute(() -> {
            readingSettlements = false;
            if (!running || failure != null || revision == settlementCheckpoint) return;
            settlementCheckpoint = revision;
            leaderboard.refreshSettlements();
            games.refreshSettlements();
        }));
    }

    private void refreshScoreboard(MinecraftServer server, ZonedDateTime now) {
        scoreboard.refresh(now, server.getPlayerManager().getCurrentPlayerCount());
    }
}
