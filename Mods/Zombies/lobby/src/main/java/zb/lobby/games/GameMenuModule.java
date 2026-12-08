package zb.lobby.games;

import zb.lib.games.GameDirectory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lib.stats.MatchResult;
import zb.lib.stats.StatMetric;
import zb.lib.stats.StatisticsModule;

public final class GameMenuModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb_lobby/games");
    private static final int PAGE_SIZE = 45;
    private final Map<UUID, Object> pendingTransfers = new HashMap<>();
    private final Map<UUID, ProfileView> profiles = new HashMap<>();
    private final MinecraftServer server;
    private final GameDirectory directory;
    private final StatisticsModule statistics;

    public GameMenuModule(MinecraftServer server, GameDirectory directory, StatisticsModule statistics) {
        this.server = server;
        this.directory = directory;
        this.statistics = statistics;
    }

    public void openCatalog(ServerPlayerEntity player) {
        open(player, Text.empty(), GameSelectionPolicy.ROWS, (viewer, screen) -> {
            CatalogPage page = new CatalogPage(screen);
            page.refresh();
            screen.onRefresh(page::refresh);
        });
    }

    private final class CatalogPage {
        private final MenuScreen screen;
        private Map<String, GameDirectory.RunningServer> last;

        private CatalogPage(MenuScreen screen) { this.screen = screen; }

        private void refresh() {
            var snapshot = directory.snapshot();
            if (!snapshot.equals(last)) {
                last = snapshot;
                renderCatalog(screen, snapshot);
            }
        }
    }

    private void renderCatalog(MenuScreen screen, Map<String, GameDirectory.RunningServer> snapshot) {
        Map<Integer, MenuScreen.Button> buttons = new HashMap<>();
        buttons.put(0, heading("playzombies"));
        boolean gameInProgress = snapshot.values().stream().anyMatch(room ->
                room.onlinePlayers() > 0 && room.phase() != GameDirectory.Phase.ENDING);
        for (GameCatalog game : GameCatalog.values()) {
            int slot = GameSelectionPolicy.slotOf(game.id());
            if (slot < 0) continue;
            List<Text> lore = new ArrayList<>(originalLore(game.id(), game.loreCount()));
            var rooms = snapshot.values().stream().filter(room -> room.gameId().equals(game.id())).toList();
            int playing = population(rooms, GameDirectory.Phase.PLAYING);
            int waiting = population(rooms, GameDirectory.Phase.WAITING);
            if (!game.playable() && gameInProgress) {
                lore.removeLast();
                lore.add(original("lore6"));
            } else {
                lore.add(original(playing > 0 ? "lore8" : "lore7", Text.literal("§7" + (playing > 0 ? playing : waiting) + "§r")));
            }
            Consumer<ServerPlayerEntity> action = game.playable() ? viewer -> openServers(viewer, game, 0) : null;
            buttons.put(slot, button(game.stack(), game.title(), action, lore));
        }
        buttons.put(18, button(new ItemStack(Items.PAPER), original("view_stat.name"), this::openProfile, originalLore("view_stat", 3)));
        buttons.put(26, button(new ItemStack(Items.ENDER_PEARL), original("rejoin.name"),
                viewer -> transfer(viewer, () -> directory.rejoin(viewer.getUuid()), t("games.join.accepted"), original("5")),
                originalLore("rejoin", 5)));
        screen.render(buttons);
    }

    private static int population(List<GameDirectory.RunningServer> rooms, GameDirectory.Phase phase) {
        return rooms.stream().filter(room -> room.phase() == phase).mapToInt(GameDirectory.RunningServer::onlinePlayers).sum();
    }

    private static List<Text> originalLore(String group, int count) {
        return IntStream.range(0, count).mapToObj(i -> (Text) original(group + ".lore." + i)).toList();
    }

    private static MenuScreen.Button heading(String id) {
        ItemStack stack = new ItemStack(Items.DIAMOND);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "minecarttext/" + id));
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, new TooltipDisplayComponent(true, new LinkedHashSet<>()));
        return new MenuScreen.Button(stack, null);
    }

    static MutableText original(String suffix, Object... args) {
        String key = "zb.mainlobby.npc." + suffix;
        return Text.translatableWithFallback(key, key, args);
    }

    public void tick() {
        profiles.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            return player == null || player.currentScreenHandler != entry.getValue().screen;
        });
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.currentScreenHandler instanceof MenuScreen screen) {
                screen.refresh();
            }
        }
    }

    public void refreshSettlements() {
        profiles.forEach((id, view) -> {
            var player = server.getPlayerManager().getPlayer(id);
            if (player != null && player.currentScreenHandler == view.screen) refreshProfile(player, view);
        });
    }

    public void settlementChanged(MatchResult match) {
        for (MatchResult.Player result : match.players()) {
            ProfileView view = profiles.get(result.uuid());
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(result.uuid());
            if (view != null && player != null && player.currentScreenHandler == view.screen) {
                refreshProfile(player, view);
            }
        }
    }

    public void disconnect(UUID player) {
        pendingTransfers.remove(player);
        profiles.remove(player);
    }

    private void openServers(ServerPlayerEntity player, GameCatalog game, int requestedPage) {
        open(player, t("games.servers", game.title()), 6, (viewer, screen) -> {
            ServerPage page = new ServerPage(screen, game, requestedPage);
            page.refresh();
            screen.onRefresh(page::refresh);
        });
    }

    private final class ServerPage {
        private final MenuScreen screen;
        private final GameCatalog game;
        private List<GameDirectory.RunningServer> last;
        private int page;

        private ServerPage(MenuScreen screen, GameCatalog game, int page) {
            this.screen = screen;
            this.game = game;
            this.page = page;
        }

        private void refresh() {
            List<GameDirectory.RunningServer> running = directory.list(game.id());
            if (running.equals(last)) {
                return;
            }
            last = running;
            page = Math.min(page, Math.max(0, (running.size() - 1) / PAGE_SIZE));
            Map<Integer, MenuScreen.Button> buttons = new HashMap<>();
            int offset = page * PAGE_SIZE;
            for (int index = offset; index < Math.min(running.size(), offset + PAGE_SIZE); index++) {
                GameDirectory.RunningServer entry = running.get(index);
                Item wool;
                if (entry.phase() == GameDirectory.Phase.ENDING) {
                    wool = Items.GRAY_WOOL;
                } else if (!entry.joinable() || entry.onlinePlayers() == entry.capacity()) {
                    wool = Items.RED_WOOL;
                } else {
                    wool = entry.phase() == GameDirectory.Phase.WAITING ? Items.LIME_WOOL : Items.YELLOW_WOOL;
                }
                Text phase = t("games.phase." + entry.phase().name().toLowerCase(Locale.ROOT));
                Text count = entry.cheats() ? t("games.unlimited_population", entry.onlinePlayers())
                        : t("games.population", entry.onlinePlayers(), entry.capacity());
                Text label = t(entry.cheats() ? "games.server_cheats" : "games.server", entry.displayName());
                buttons.put(index - offset, button(wool, label, viewer ->
                        transfer(viewer, () -> directory.join(viewer.getUuid(), game.id(), entry.serverId())), phase, count));
            }
            if (running.isEmpty()) {
                buttons.put(22, button(Items.BARRIER, t("games.empty"), null));
            }
            if (page > 0) {
                buttons.put(45, button(Items.ARROW, t("games.previous"), viewer -> openServers(viewer, game, page - 1)));
            }
            buttons.put(49, button(Items.ARROW, original("back.name"), GameMenuModule.this::openCatalog, original("back.lore.0")));
            if (directory.canCreate(game.id())) {
                buttons.put(51, button(Items.CRAFTING_TABLE, t("games.create_room"), viewer -> openRoomRules(viewer, game, page)));
            }
            if (offset + PAGE_SIZE < running.size()) {
                buttons.put(53, button(Items.ARROW, t("games.next"), viewer -> openServers(viewer, game, page + 1)));
            }
            screen.render(buttons);
        }
    }

    private static final List<ProfileTile> STAT_TILES = List.of(
            new ProfileTile("ee", "ee_stat", 12, Items.ZOMBIE_HEAD),
            new ProfileTile("lab", "lab_stat", 14, Items.ZOMBIE_HEAD),
            new ProfileTile(null, "global_stat", 26, Items.PAPER));
    private static final List<StatMetric> STAT_LINES = List.of(StatMetric.TOTAL_ROUNDS, StatMetric.WINS,
            StatMetric.HIGHEST_ROUND, StatMetric.ZOMBIE_KILLS, StatMetric.REVIVES, StatMetric.DOORS_OPENED,
            StatMetric.WINDOWS_REPAIRED, StatMetric.KNOCKDOWNS, StatMetric.DEATHS);

    private void openProfile(ServerPlayerEntity player) {
        open(player, Text.empty(), 3, (viewer, screen) -> {
            ProfileView view = new ProfileView(screen);
            profiles.put(viewer.getUuid(), view);
            renderProfile(view);
            refreshProfile(viewer, view);
        });
    }

    private void refreshProfile(ServerPlayerEntity player, ProfileView view) {
        if (view.querying) {
            view.refreshAgain = true;
            return;
        }
        view.querying = true;
        var queries = STAT_TILES.stream().map(tile -> statistics.profile(tile.gameId, player.getUuid())).toList();
        CompletableFuture.allOf(queries.toArray(CompletableFuture[]::new)).whenComplete((unused, error) -> server.execute(() -> {
            view.querying = false;
            if (player.currentScreenHandler != view.screen || profiles.get(player.getUuid()) != view) {
                return;
            }
            if (error != null) {
                LOGGER.error("Could not load lobby statistics", error);
            } else {
                view.values = queries.stream().map(CompletableFuture::join).toList();
                renderProfile(view);
            }
            if (view.refreshAgain) {
                view.refreshAgain = false;
                refreshProfile(player, view);
            }
        }));
    }

    private void renderProfile(ProfileView view) {
        Map<Integer, MenuScreen.Button> buttons = new HashMap<>();
        for (int i = 0; i < STAT_TILES.size(); i++) {
            ProfileTile tile = STAT_TILES.get(i);
            Map<StatMetric, Long> values = view.values.isEmpty() ? Map.of() : view.values.get(i);
            List<Text> lore = new ArrayList<>();
            for (int j = 0; j < STAT_LINES.size(); j++) {
                if (j == 3) {
                    lore.add(Text.empty());
                }
                long value = values.getOrDefault(STAT_LINES.get(j), 0L);
                lore.add(original(tile.key + ".lore." + j, Text.literal("§a" + value + "§r")));
            }
            buttons.put(tile.slot, button(new ItemStack(tile.icon), original(tile.key + ".name"), null, lore));
        }
        buttons.put(18, button(Items.ARROW, original("back.name"), this::openCatalog, original("back.lore.0")));
        view.screen.render(buttons);
    }

    private void openRoomRules(ServerPlayerEntity player, GameCatalog game, int returnPage) {
        open(player, t("games.create_room"), 3, (viewer, screen) -> screen.render(Map.of(
                11, button(Items.LIME_WOOL, t("games.create_official"), owner -> createRoom(owner, game, false),
                        t("games.create_official_desc")),
                15, button(Items.ORANGE_WOOL, t("games.create_cheats"), owner -> createRoom(owner, game, true),
                        t("games.create_cheats_desc")),
                22, button(Items.ARROW, original("back.name"), owner -> openServers(owner, game, returnPage))
        )));
    }

    private void createRoom(ServerPlayerEntity player, GameCatalog game, boolean cheats) {
        UUID id = player.getUuid();
        var connection = player.networkHandler;
        transfer(player, () -> directory.createRoom(id, game.id(), cheats, progress -> server.execute(() -> {
            ServerPlayerEntity current = server.getPlayerManager().getPlayer(id);
            if (current == null || current.networkHandler != connection) return;
            current.sendMessage(GameCreationProgressText.of(progress), false);
        })), t("games.create_accepted"), null, 330);
    }


    private record ProfileTile(String gameId, String key, int slot, Item icon) {}

    private void transfer(ServerPlayerEntity player, java.util.function.Supplier<CompletionStage<GameDirectory.JoinResult>> action) {
        transfer(player, action, t("games.join.accepted"));
    }

    private void transfer(ServerPlayerEntity player, java.util.function.Supplier<CompletionStage<GameDirectory.JoinResult>> action,
                          Text accepted) {
        transfer(player, action, accepted, null);
    }

    private void transfer(ServerPlayerEntity player, java.util.function.Supplier<CompletionStage<GameDirectory.JoinResult>> action,
                          Text accepted, Text missingRoom) {
        transfer(player, action, accepted, missingRoom, 10);
    }

    private void transfer(ServerPlayerEntity player, java.util.function.Supplier<CompletionStage<GameDirectory.JoinResult>> action,
                          Text accepted, Text missingRoom, int timeoutSeconds) {
        UUID id = player.getUuid();
        var connection = player.networkHandler;
        Object request = new Object();
        if (pendingTransfers.putIfAbsent(id, request) != null) {
            return;
        }
        action.get().toCompletableFuture().copy().orTimeout(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS).whenComplete((result, error) ->
                server.execute(() -> {
                    if (!pendingTransfers.remove(id, request)) {
                        return;
                    }
                    ServerPlayerEntity current = server.getPlayerManager().getPlayer(id);
                    if (current == null || current.networkHandler != connection) {
                        return;
                    }
                    if (error != null) {
                        LOGGER.warn("Could not complete a lobby server transfer", error);
                    }
                    GameDirectory.JoinResult status = error == null && result != null ? result : GameDirectory.JoinResult.UNAVAILABLE;
                    if (status == GameDirectory.JoinResult.ACCEPTED) {
                        current.sendMessage(accepted);
                    } else if (status == GameDirectory.JoinResult.NOT_FOUND && missingRoom != null) {
                        current.sendMessage(missingRoom);
                    } else {
                        current.sendMessage(t("games.join." + status.name().toLowerCase(Locale.ROOT)));
                    }
                }));
    }

    private void open(ServerPlayerEntity player, Text title, int rows, Setup setup) {
        if (player.currentScreenHandler instanceof MenuScreen) {
            // Keep the client menu open while switching handlers.
            player.onHandledScreenClosed();
        }
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, inventory, owner) -> {
            MenuScreen screen = new MenuScreen(id, inventory, rows);
            setup.init(player, screen);
            return screen;
        }, title));
    }

    private static MenuScreen.Button button(Item item, Text name, Consumer<ServerPlayerEntity> click, Text... lore) {
        return button(new ItemStack(item), name, click, List.of(lore));
    }

    private static MenuScreen.Button button(ItemStack stack, Text name, Consumer<ServerPlayerEntity> click, List<Text> lore) {
        stack.set(DataComponentTypes.CUSTOM_NAME, LobbyTextStyle.upright(name));
        if (!lore.isEmpty()) {
            stack.set(DataComponentTypes.LORE, new LoreComponent(lore.stream().map(LobbyTextStyle::upright).toList()));
        }
        return new MenuScreen.Button(stack, click);
    }


    private static Text t(String key, Object... arguments) {
        return Text.translatable("zb.lobby." + key, arguments);
    }

    @FunctionalInterface
    private interface Setup {
        void init(ServerPlayerEntity player, MenuScreen screen);
    }

    private static final class ProfileView {
        final MenuScreen screen;
        List<Map<StatMetric, Long>> values = List.of();
        boolean querying;
        boolean refreshAgain;

        ProfileView(MenuScreen screen) {
            this.screen = screen;
        }
    }
}
