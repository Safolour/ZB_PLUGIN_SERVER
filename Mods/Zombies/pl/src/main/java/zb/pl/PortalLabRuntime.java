package zb.pl;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Optional;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.nbt.NbtElement;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.pl.economy.MatchEconomy;
import zb.pl.debug.KitModule;
import zb.pl.debug.KitStore;
import zb.pl.map.MapRuntime;
import zb.pl.Zombies;
import zb.pl.element.ElementalReactions;
import zb.pl.equipment.LoadoutModule;
import zb.pl.equipment.ArmorModule;
import zb.pl.instance.LocalPreviewLink;
import zb.lib.games.GameDirectory;
import zb.lib.command.PrivilegedCommands;
import zb.pl.map.AttributePanel;
import zb.lib.chat.SocialNetwork;
import zb.lib.instance.LinkedRoom;
import zb.lib.settings.SettingsStore;
import zb.lib.stats.StatisticsModule;
import zb.lib.storage.LobbyDatabase;
import zb.lib.storage.ZombiesData;
import zb.pl.settings.SharedPlSettings;
import zb.pl.lifecycle.MatchModule;
import zb.pl.map.PortalLabMap;
import zb.pl.map.ArenaTerrain;
import zb.pl.map.CoreDoor;
import zb.pl.map.NuclearBombEncounter;
import zb.pl.map.ObserverEyes;
import zb.pl.map.LabFloor;
import zb.pl.map.LabLava;
import zb.pl.player.MapHazardDamage;
import zb.pl.map.temperature.TemperatureModule;
import zb.pl.map.guardian.GuardianEncounter;
import zb.pl.map.firelord.FirelordEncounter;
import zb.pl.map.firelord.escape.TerminalInput;
import zb.pl.map.origin.OriginEncounter;
import zb.pl.map.monhan.Monhan;
import zb.pl.map.PortalStage;
import zb.pl.mob.CombatMobs;
import zb.pl.round.RoundModule;
import zb.pl.round.WaveCatalog;
import zb.pl.player.PlayerRecovery;
import zb.pl.presentation.ActorVisibility;
import zb.pl.presentation.MatchActionBar;
import zb.pl.presentation.MatchNotices;
import zb.pl.powerup.Powerup;
import zb.pl.player.QueuedSkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.powerup.PowerupSchedule;
import zb.pl.result.CompletedMatch;
import zb.pl.result.LocalResults;
import zb.pl.shop.WallShops;
import zb.pl.shop.ArmorShop;
import zb.pl.shop.UpgradeMachine;
import zb.pl.settings.LocalPlSettings;
import zb.pl.settings.PlPreferences;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlSettings;
import zb.pl.shop.PerkVending;
import zb.pl.perk.PerkCombat;
import zb.pl.perk.PlayerPerks;
import zb.pl.shop.lucky.LuckyAwards;
import zb.pl.shop.lucky.LuckyChest;
import zb.pl.map.PracticeTarget;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.LightningStrike;
import zb.pl.weapon.KnifeModule;
import zb.pl.weapon.MeleeCombat;
import zb.pl.weapon.Puncher;
import zb.pl.weapon.RangedSkills;

/** Dedicated PL process. This class wires the systems together. */
public final class PortalLabRuntime implements MapRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb-pl");
    private static GunModule guns;
    private static MatchModule match;
    private static KnifeModule knives;
    private static MeleeCombat melee;
    private static RangedSkills rangedSkills;
    private Puncher puncher;
    private PracticeTarget practice;
    private AttributePanel attributes;
    private CombatMobs mobs;
    private PlayerRecovery recovery;
    private LocalResults results;
    private WallShops wallShops;
    private ArmorShop armorShop;
    private UpgradeMachine upgradeMachine;
    private Monhan monhan;
    private LuckyChest luckyChest;
    private PlayerPerks playerPerks;
    private PerkVending perkVending;
    private CoreDoor coreDoor;
    private TemperatureModule temperature;
    private RoundModule rounds;
    private ElementalReactions elements;
    private PowerupModule powerups;
    private ExecutorService resultWriter;
    private PlSettings.Store settingsStore;
    private LobbyDatabase sharedDatabase;
    private KitStore kitStore;
    private KitModule kitModule;
    private StatisticsModule sharedStatistics;
    private LinkedRoom linkedRoom;
    private SocialNetwork social;
    private static PlSettings settings;
    private final LocalPreviewLink previewLink = new LocalPreviewLink();
    private final Map<UUID, ServerPlayerEntity> arrivals = new LinkedHashMap<>();

    public static PlPreferences.Detail particleDetail(ServerPlayerEntity viewer, boolean weapon) {
        var snapshot = settings == null ? PlPreferences.DEFAULT : settings.preferences(viewer.getUuid());
        return weapon ? snapshot.weaponParticles() : snapshot.otherParticles();
    }

    @Override
    public void leftClick(ServerPlayerEntity player) {
        if (match != null) match.leftClick(player);
        if (rangedSkills != null && rangedSkills.use(player)) return;
        if (melee != null) melee.swing(player);
        if (guns != null) guns.leftClick(player);
    }

    @Override
    public void dropAction(ServerPlayerEntity player) {
        if (guns != null && match != null && match.canUseShop(player)) guns.dropAction(player);
    }

    @Override
    public boolean preventDrop(ServerPlayerEntity player, net.minecraft.item.ItemStack stack) {
        return match != null && match.preventDrop(player, stack);
    }

    @Override
    public void swapAction(ServerPlayerEntity player) {
        if (guns != null && match != null && match.canUseShop(player)) guns.swapAction(player);
    }

    @Override
    public boolean customClick(ServerPlayerEntity player, Identifier id, Optional<NbtElement> payload) {
        if (!TerminalInput.ID.equals(id)) return false;
        if (match != null) TerminalInput.decode(payload).ifPresent(input -> match.terminalClick(player, input.attempt(), input.cell()));
        return true;
    }

    @Override
    public boolean announcesAdmission() { return true; }

    @Override
    public boolean allowsMobTarget(ServerPlayerEntity player) {
        return match != null && match.canUseShop(player);
    }

    @Override
    public boolean inventoryLocked(ServerPlayerEntity player) {
        return match != null && match.lockInventory(player);
    }

    @Override
    public boolean acceptNativeDamage(ServerPlayerEntity player, DamageSource source, float amount) {
        return match != null && match.acceptNativeDamage(player, source, amount);
    }

    @Override
    public void register() {
        var loadout = new LoadoutModule();
        var actionBar = new MatchActionBar();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            try {
                var gameDirectory = FabricLoader.getInstance().getGameDir();
                var instance = Zombies.instance();
                if (instance != null && instance.connection() != null) {
                    var sharedRoot = instance.connection().dataRoot();
                    sharedDatabase = new LobbyDatabase(sharedRoot.resolve(ZombiesData.DATABASE));
                    kitStore = new KitStore(sharedRoot.resolve("kits.sqlite3"));
                    sharedStatistics = new StatisticsModule(sharedDatabase, ignored -> {});
                    settingsStore = new SharedPlSettings(new SettingsStore(sharedDatabase));
                    linkedRoom = new LinkedRoom(instance, gameDirectory);
                } else {
                    var resultDirectory = Files.createDirectories(gameDirectory.resolve("data/zb_pl"));
                    sharedDatabase = new LobbyDatabase(resultDirectory.resolve("chat.sqlite3"));
                    kitStore = new KitStore(resultDirectory.resolve("kits.sqlite3"));
                    results = new LocalResults(resultDirectory.resolve("matches.sqlite"));
                    settingsStore = new LocalPlSettings(resultDirectory.resolve("settings.sqlite"));
                }
                resultWriter = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("zb-pl-results").factory());
            } catch (Exception failure) {
                throw new IllegalStateException("Cannot initialize PL storage", failure);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            actionBar.reset();
            settings = new PlSettings(server, settingsStore, resultWriter, this::returnToLobby);
            var map = new PortalLabMap(server.getOverworld());
            guns = new GunModule(actionBar, player -> match != null && match.canUseShop(player),
                    mob -> elements != null && elements.fireEnemy(mob), () -> match == null ? 0 : match.onlineParticipants(),
                    PlParticles.AUDIENCE, new GunModule.TargetRules(
                            target -> target.getCommandTags().contains("zb.pl.neutralization_ghast"),
                            target -> target.getCommandTags().contains("skill.firelord.shield")));
            knives = new KnifeModule();
            puncher = new Puncher(guns);
            melee = new MeleeCombat(guns, knives, puncher, player -> match != null && match.canUseShop(player));
            var vortices = new GravityVortices(guns, () -> rounds.status().round() == 40);
            practice = new PracticeTarget(server.getOverworld(), guns);
            var economy = new MatchEconomy();
            var overworld = server.getOverworld();
            attributes = new AttributePanel(overworld);
            powerups = new PowerupModule(overworld, economy, guns, "zb.pl.powerup",
                    PortalStage::monsterDropPosition, MatchNotices::powerupTitle,
                    (at, round) -> PlParticles.otherLevels(overworld, ParticleTypes.WHITE_SMOKE,
                            at.add(0, 1, 0), 30, round == 40 ? 15 : -1, 0.1));
            var lightning = new LightningStrike(guns, economy, powerups::gold, target -> target.getCommandTags().contains("zb.pl.escape_ray_target"));
            rangedSkills = new RangedSkills(guns, vortices, lightning, player -> match != null && match.canUseShop(player), LoadoutModule::firstEmptySkillSlot);
            var windows = map.windows(actionBar, playerId -> {
                int gold = powerups.gold(10);
                economy.award(playerId, gold);
                return gold;
            });
            temperature = new TemperatureModule(overworld);
            var skillHits = new QueuedSkillDamage((player, tenths, cause) -> match.applyQueuedSkillDamage(player, tenths, cause));
            elements = new ElementalReactions(overworld, skillHits, player -> match != null && match.canUseShop(player),
                    () -> rounds != null && rounds.status().round() == 40);
            var mapHazardDamage = new MapHazardDamage(overworld);
            mobs = new CombatMobs(overworld, windows, guns, economy, powerups, temperature.model()::gunPercent,
                    player -> match.hitDropshipBomb(player),
                    (player, tenths, cause) -> match.applySkillDamage(player, tenths, cause),
                    (player, tenths) -> match.chipRedHealth(player, tenths), elements,
                    (player, tenths) -> mapHazardDamage.hit(MapHazardDamage.Hazard.BLAZE_FIRE, player, tenths),
                    new MapHazardDamage.Router() {
                        @Override public void hit(MapHazardDamage.Hazard hazard, ServerPlayerEntity player, int tenths) {
                            mapHazardDamage.hit(hazard, player, tenths);
                        }

                        @Override public void hitFrom(MapHazardDamage.Hazard hazard, Entity attacker, ServerPlayerEntity player, int tenths) {
                            mapHazardDamage.hitFrom(hazard, attacker, player, tenths);
                        }
                    },
                    (at, tenths) -> rounds != null && rounds.shelterHit(at, tenths),
                    (player, cause) -> {
                        if (match.canUseShop(player)) match.downThenEliminate(player, cause);
                    });
            var terrain = new ArenaTerrain(overworld);
            var floor = new LabFloor(overworld, terrain);
            var lava = new LabLava(overworld, (player, tenths) -> mapHazardDamage.hit(MapHazardDamage.Hazard.LAVA, player, tenths));
            var guardians = new GuardianEncounter(overworld, terrain, floor, lava, guns, economy, powerups,
                    temperature.model()::gunPercent, mapHazardDamage,
                    mobs::spawnGuardianBlazes, mobs::clearGuardianBlazes, () -> match.expireDownedParticipants(),
                    () -> match.lowerDownedDuringTide());
            coreDoor = new CoreDoor(overworld, map, economy);
            wallShops = new WallShops(overworld, economy, guns, actionBar);
            upgradeMachine = new UpgradeMachine(overworld, economy, guns, knives, puncher);
            var firelord = new FirelordEncounter(overworld, terrain, coreDoor, temperature.model(), guns, economy, powerups, mobs, wallShops,
                    (player, tenths, cause) -> match.applyImmediateSkillDamage(player, tenths, cause),
                    (player, cause) -> match.applyForcedDown(player, cause), skillHits,
                    () -> match.participantCount(), player -> match != null && match.participating(player),
                    player -> match != null && match.canUseShop(player),
                    (player, destination) -> match.returnFromCore(player, destination), elements);
            powerups.effects(windows::restoreAll, () -> {
                temperature.purify();
                mobs.purify();
                firelord.purified();
            }, windows::bringDropInside, () -> monhan.refillStoredWeapon());
            rounds = new RoundModule(WaveCatalog.load(), windows, new PortalStage(overworld), floor, lava, temperature::announceNether, mobs, guns,
                    new PowerupSchedule(overworld.getRandom()), guardians, firelord,
                    new NuclearBombEncounter(overworld, player -> recovery.state(player.getUuid()),
                            (player, cause) -> match.downThenEliminate(player, cause)),
                    new ObserverEyes(overworld,
                            (player, tenths) -> mapHazardDamage.hit(MapHazardDamage.Hazard.OBSERVER_EYE, player, tenths)),
                    new OriginEncounter(overworld, terrain, guns, economy, powerups, temperature.model()::gunPercent,
                            skillHits, (player, tenths, cause) -> match.applyImmediateSkillDamage(player, tenths, cause),
                            (player, tenths, cause) -> match.applySkillDamage(player, tenths, cause),
                            (player, ignored, cause) -> match.applyForcedDown(player, cause), at -> match.livingParticipantsNear(at),
                            (player, cause) -> match.eliminate(player, cause), (player, offset) -> match.moveArena(player, offset),
                            offset -> match.moveShops(offset)));
            playerPerks = new PlayerPerks(player -> match != null && match.canUseShop(player));
            kitModule = new KitModule(kitStore, guns, playerPerks);
            perkVending = new PerkVending(overworld, economy, playerPerks, () -> rounds.status().round());
            var perkCombat = new PerkCombat(guns, vortices, lightning, economy, powerups, () -> match.onlineParticipants(),
                    player -> match.participating(player), elements::fireEnemy, mobs::hasScheduledDrop);
            guns.perkCombat(perkCombat);
            recovery = new PlayerRecovery(overworld, actionBar, player -> {
                perkCombat.downed(player);
                elements.extinguish(player);
                lava.resetPlayer(player);
                mapHazardDamage.clear(player);
            }, player -> {
                playerPerks.clear(player);
                elements.extinguish(player);
                lava.resetPlayer(player);
                mapHazardDamage.clear(player);
            });
            luckyChest = map.luckyChest(economy, () -> rounds.status().round(),
                    () -> java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).getMonth(),
                    () -> powerups.active(Powerup.SHOPPINGSPREE), new LuckyAwards(guns, puncher, rangedSkills, LoadoutModule::firstEmptyWeaponSlot));
            monhan = new Monhan(overworld, economy, guns, luckyChest, playerPerks, new Monhan.Services(
                    player -> match != null && match.canUseShop(player), () -> rounds.status().round(),
                    () -> match.onlineParticipants(), () -> match.hasDeadParticipant(), () -> match.reviveParticipants(),
                    coreDoor::isSealed, temperature::raise, () -> {
                        temperature.purify();
                        firelord.purified();
                    }, temperature.model()::temperature));
            var armor = new ArmorModule();
            armorShop = new ArmorShop(server.getOverworld(), economy, armor);
            var instance = Zombies.instance();
            match = new MatchModule(server, map, economy, loadout, guns, practice, rounds, recovery, this::saveResult,
                    wallShops, armor, armorShop, knives, puncher, rangedSkills, upgradeMachine, monhan, luckyChest,
                    playerPerks, perkVending, perkCombat, powerups, coreDoor, temperature, floor, elements, skillHits,
                    mapHazardDamage, this::returnToLobby, attributes, instance.cheats(), instance.manualStart(), instance.standalone());
            previewLink.start(server);
            publishStatus(server);
            var identity = Zombies.identity();
            social = new SocialNetwork(server, sharedDatabase, identity.serverName(), identity.number(), linkedRoom != null);
            LOGGER.info("Starting {} ({})", identity.serverName(), identity.roomId());
        });
        // JOIN fires while PlayerManager is still sending setup packets and before adding the player to its list.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> arrivals.put(handler.player.getUuid(), handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
            arrivals.remove(handler.player.getUuid(), handler.player);
            if (match != null && server.getPlayerManager().getPlayer(handler.player.getUuid()) != handler.player) {
                var successor = server.getPlayerManager().getPlayer(handler.player.getUuid());
                if (successor != null) return;
            }
            if (match != null) match.disconnected(handler.player);
            if (settings != null) settings.disconnected(handler.player);
        }));
        ServerTickEvents.START_WORLD_TICK.register(world -> {
            if (guns != null && world == world.getServer().getOverworld()) guns.tickKnockback(world);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (match == null) return;
            if (!arrivals.isEmpty()) {
                var queued = List.copyOf(arrivals.values());
                arrivals.clear();
                for (var player : queued) {
                    if (server.getPlayerManager().getPlayer(player.getUuid()) == player) {
                        match.joined(player);
                        if (!player.isRemoved()) settings.joined(player);
                    }
                }
            }
            settings.tick();
            match.tick();
            if (server.getTicks() % 20 == 0) publishStatus(server);
            guns.tick(server.getPlayerManager().getPlayerList());
            knives.tick(server.getPlayerManager().getPlayerList());
            puncher.tick();
            melee.tick();
            rangedSkills.tick(server.getPlayerManager().getPlayerList());
            actionBar.flush(server.getPlayerManager().getPlayerList());
        });
        UseItemCallback.EVENT.register((player, world, hand) -> rightClick(loadout, player, hand));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (player instanceof ServerPlayerEntity member && luckyChest != null && luckyChest.owns(world, hit.getBlockPos())) {
                if (hand == Hand.MAIN_HAND && match != null && match.canUseShop(member)) luckyChest.use(member);
                return ActionResult.CONSUME;
            }
            if (player instanceof ServerPlayerEntity member && hand == Hand.MAIN_HAND && match != null
                    && match.canUseShop(member) && rounds.useBlock(member, hit.getBlockPos())) return ActionResult.CONSUME;
            return rightClick(loadout, player, hand);
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity member && hand == Hand.MAIN_HAND && match != null) {
                if (attributes.owns(entity)) {
                    if (hit == null && match.isWaiting(member)) attributes.click(member, entity);
                    return ActionResult.CONSUME;
                }
                if (match.canUseShop(member) && recovery.clickRescue(member, entity)) return ActionResult.CONSUME;
            }
            if (player instanceof ServerPlayerEntity member && hand == Hand.MAIN_HAND && match != null
                    && match.canUseShop(member) && rounds.use(member, entity, hit == null)) return ActionResult.CONSUME;
            if (player instanceof ServerPlayerEntity reader && hand == Hand.MAIN_HAND && temperature != null && temperature.owns(entity)) {
                if (hit == null) temperature.help(reader);
                return ActionResult.CONSUME;
            }
            if (player instanceof ServerPlayerEntity visitor && hand == Hand.MAIN_HAND && coreDoor != null && coreDoor.owns(entity)) {
                if (hit == null && match != null && match.canUseShop(visitor)) coreDoor.use(visitor);
                return ActionResult.CONSUME;
            }
            if (player instanceof ServerPlayerEntity member && hand == Hand.MAIN_HAND && perkVending != null && perkVending.owns(entity)) {
                if (hit == null && match != null && match.canUseShop(member)) perkVending.open(member, match::canUseShop);
                return ActionResult.CONSUME;
            }
            if (player instanceof ServerPlayerEntity visitor && hand == Hand.MAIN_HAND && monhan != null && monhan.use(visitor, entity, hit == null)) {
                return ActionResult.SUCCESS;
            }
            if (player instanceof ServerPlayerEntity viewer && hand == Hand.MAIN_HAND && upgradeMachine != null && upgradeMachine.owns(entity)) {
                if (hit == null && match != null && match.canUseShop(viewer)) upgradeMachine.use(viewer);
                return ActionResult.SUCCESS;
            }
            if (player instanceof ServerPlayerEntity viewer && hand == Hand.MAIN_HAND && armorShop != null && armorShop.owns(entity)) {
                if (match != null && match.canUseShop(viewer)) armorShop.open(viewer,
                        member -> match != null && match.canUseShop(member));
                return ActionResult.SUCCESS;
            }
            if (player instanceof ServerPlayerEntity serverPlayer && hand == Hand.MAIN_HAND && wallShops != null && wallShops.owns(entity)) {
                if (match != null && match.canUseShop(serverPlayer)) wallShops.use(serverPlayer, entity);
                return ActionResult.SUCCESS;
            }
            return rightClick(loadout, player, hand);
        });
        AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (!(player instanceof ServerPlayerEntity attacker) || match == null) return ActionResult.PASS;
            if (hand == Hand.MAIN_HAND && attributes.owns(target)) {
                if (match.isWaiting(attacker)) attributes.click(attacker, target);
                return ActionResult.FAIL;
            }
            if (hand == Hand.MAIN_HAND && match.canUseShop(attacker) && recovery.clickRescue(attacker, target)) return ActionResult.FAIL;
            if (!match.participating(attacker) && !match.isWaiting(attacker)) return ActionResult.FAIL;
            if (!match.lockInventory(attacker)) return ActionResult.PASS;
            if (hand == Hand.MAIN_HAND && match.canUseShop(attacker)) {
                if (!rangedSkills.use(attacker)) melee.attack(attacker, target);
            }
            return ActionResult.FAIL;
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.entity.mob.MobEntity actor) ActorVisibility.hideMobName(actor);
            if (practice != null) practice.onLoad(entity);
            if (attributes != null) attributes.onLoad(entity);
            if (mobs != null) mobs.onLoad(entity);
            if (recovery != null) recovery.onLoad(entity);
            if (wallShops != null) wallShops.onLoad(entity);
            if (armorShop != null) armorShop.onLoad(entity);
            if (guns != null) guns.onLoad(entity);
            if (rangedSkills != null) rangedSkills.onLoad(entity);
            if (upgradeMachine != null) upgradeMachine.onLoad(entity);
            if (monhan != null) monhan.onLoad(entity);
            if (luckyChest != null) luckyChest.onLoad(entity);
            if (perkVending != null) perkVending.onLoad(entity);
            if (powerups != null) powerups.onLoad(entity);
            if (coreDoor != null) coreDoor.onLoad(entity);
            if (temperature != null) temperature.onLoad(entity);
            if (rounds != null) rounds.onLoad(entity);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (match == null) return true;
            if (source.getAttacker() instanceof ServerPlayerEntity attacker && !match.canUseShop(attacker)) return false;
            return !(entity instanceof ServerPlayerEntity player) || match.allowsDamage(player);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayerEntity player && taken > 0
                    && (match == null || !match.isDamageFeedback(source))) {
                if (temperature != null) temperature.model().playerHit();
                if (elements != null) elements.struckBy(player, source.getAttacker());
            }
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof ServerPlayerEntity player) || match == null || !match.preventDeath(player, source));
        PrivilegedCommands.EVENT.register((source, command) -> {
            if (match != null) match.privilegedCommand();
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("start").executes(context -> match == null ? 0 : match.start(context.getSource().getPlayer()))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("round").requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.argument("round", IntegerArgumentType.integer(1, 70)).executes(context ->
                                match == null ? 0 : match.debugRound(context.getSource().getPlayer(),
                                        IntegerArgumentType.getInteger(context, "round"))))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("gold").requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.argument("amount", IntegerArgumentType.integer(0)).executes(context ->
                                match == null ? 0 : match.debugGold(context.getSource().getPlayer(),
                                        IntegerArgumentType.getInteger(context, "amount"))))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("menu").requires(source -> source.hasPermissionLevel(2) && source.getPlayer() != null)
                        .executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "", 0, ""))
                        .then(CommandManager.literal("items").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "items", 0, "")))
                        .then(CommandManager.literal("freeze").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "freeze", 0, "")))
                        .then(CommandManager.literal("restart").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "restart", 0, "")))
                        .then(CommandManager.literal("reset").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "reset", 0, "")))
                        .then(CommandManager.literal("guns").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "guns", 0, "")))
                        .then(CommandManager.literal("perks").executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "perks", 0, "")))
                        .then(CommandManager.literal("skills").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "skills", 0, "")))
                        .then(CommandManager.literal("powers").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "powers", 0, "")))
                        .then(CommandManager.literal("melee").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "melee", 0, "")))
                        .then(CommandManager.literal("ammo").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "ammo", 0, "")))
                        .then(CommandManager.literal("gold").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "gold", 0, "")))
                        .then(CommandManager.literal("clearhand").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "clearhand", 0, "")))
                        .then(CommandManager.literal("clearperks").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "clearperks", 0, "")))
                        .then(CommandManager.literal("clear").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "clear", 0, "")))
                        .then(CommandManager.literal("function").then(CommandManager.argument("threshold", IntegerArgumentType.integer(200, 1000)).executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "function",
                                        IntegerArgumentType.getInteger(context, "threshold"), ""))))
                        .then(CommandManager.literal("gun").then(CommandManager.argument("id", StringArgumentType.word()).executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "gun", 0, StringArgumentType.getString(context, "id")))))
                        .then(CommandManager.literal("perk").then(CommandManager.argument("id", StringArgumentType.word())
                                .executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "perk", 1,
                                        StringArgumentType.getString(context, "id")))
                                .then(CommandManager.argument("level", IntegerArgumentType.integer(1, 10)).executes(context ->
                                        match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "perk",
                                                IntegerArgumentType.getInteger(context, "level"), StringArgumentType.getString(context, "id"))))))
                        .then(CommandManager.literal("skill").then(CommandManager.argument("id", StringArgumentType.word()).executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "skill", 0, StringArgumentType.getString(context, "id")))))
                        .then(CommandManager.literal("power").then(CommandManager.argument("id", StringArgumentType.word()).executes(context ->
                                match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "power", 0, StringArgumentType.getString(context, "id")))))
                        .then(CommandManager.literal("knife").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "knife", 0, ""))
                                .then(CommandManager.literal("ultimate").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "knife", 0, "ultimate"))))
                        .then(CommandManager.literal("puncher").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "puncher", 0, ""))
                                .then(CommandManager.literal("ultimate").executes(context -> match == null ? 0 : match.debugMenu(context.getSource().getPlayer(), "puncher", 0, "ultimate"))))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("kit").requires(source -> source.hasPermissionLevel(2) && source.getPlayer() != null)
                        .executes(context -> runKitCommand(context, "list", "", ""))
                        .then(CommandManager.literal("save").executes(context -> runKitCommand(context, "save", "", ""))
                                .then(CommandManager.argument("name", StringArgumentType.word()).executes(context ->
                                        runKitCommand(context, "save", StringArgumentType.getString(context, "name"), ""))))
                        .then(CommandManager.literal("list").executes(context -> runKitCommand(context, "list", "", "")))
                        .then(CommandManager.literal("load").then(CommandManager.argument("name", StringArgumentType.word()).executes(context ->
                                runKitCommand(context, "load", StringArgumentType.getString(context, "name"), ""))))
                        .then(CommandManager.literal("rename").then(CommandManager.argument("old", StringArgumentType.word())
                                .then(CommandManager.argument("new", StringArgumentType.word()).executes(context ->
                                        runKitCommand(context, "rename", StringArgumentType.getString(context, "old"), StringArgumentType.getString(context, "new"))))))
                        .then(CommandManager.literal("delete").then(CommandManager.argument("name", StringArgumentType.word()).executes(context ->
                                runKitCommand(context, "delete", StringArgumentType.getString(context, "name"), ""))))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal(LoadoutModule.BOOK_COMMAND).executes(context -> {
                    var player = context.getSource().getPlayer();
                    if (player == null || match == null || !match.isWaiting(player)) return 0;
                    loadout.restoreBook(player);
                    return Command.SINGLE_SUCCESS;
                })));

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                CommandManager.literal("setting").requires(source -> source.getPlayer() != null)
                        .executes(context -> settings == null ? 0 : settings.open(context.getSource().getPlayerOrThrow()))));
        {
            CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                    CommandManager.literal("hub").requires(source -> source.getPlayer() != null).executes(context -> {
                        returnToLobby(context.getSource().getPlayerOrThrow());
                        return Command.SINGLE_SUCCESS;
                    })));
        }
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            previewLink.stop();
            if (social != null) social.close();
            social = null;
            if (linkedRoom != null) linkedRoom.close();
            linkedRoom = null;
            var stopping = match;
            match = null;
            if (stopping != null) stopping.stop();
            if (settings != null) settings.stop();
            settings = null;
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (resultWriter != null) resultWriter.close();
            resultWriter = null;
            if (sharedDatabase != null) sharedDatabase.close();
            sharedDatabase = null;
            sharedStatistics = null;
            kitStore = null;
            kitModule = null;
            results = null;
            settingsStore = null;
            practice = null;
            attributes = null;
            mobs = null;
            recovery = null;
            wallShops = null;
            armorShop = null;
            coreDoor = null;
            temperature = null;
            rounds = null;
            powerups = null;
            guns = null;
            knives = null;
            match = null;
            arrivals.clear();
        });
    }

    private void returnToLobby(ServerPlayerEntity player) {
        if (linkedRoom != null) linkedRoom.returnToLobby(player);
        else previewLink.returnToLobby(player);
    }

    private void publishStatus(net.minecraft.server.MinecraftServer server) {
        if (linkedRoom == null) {
            previewLink.publish(server, match.phase(), match.capacity());
            return;
        }
        var phase = switch (match.phase()) {
            case WAITING -> GameDirectory.Phase.WAITING;
            case RUNNING -> GameDirectory.Phase.PLAYING;
            case FINISHING -> GameDirectory.Phase.ENDING;
        };
        int max = server.getPlayerManager().getMaxPlayerCount();
        if (phase == GameDirectory.Phase.WAITING) max = Math.min(max, match.capacity());
        int count = Math.min(max, server.getPlayerManager().getCurrentPlayerCount());
        linkedRoom.publish(phase, count, max);
    }

    private int runKitCommand(CommandContext<ServerCommandSource> context, String action, String first, String second) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        KitModule current = kitModule;
        if (player == null || current == null) return 0;
        try {
            return switch (action) {
                case "save" -> {
                    String name = first.isEmpty() ? current.defaultName() : first;
                    current.save(context.getSource().getServer(), player, name);
                    player.sendMessage(Text.translatable("zb.debug.kit.saved", name), false);
                    yield Command.SINGLE_SUCCESS;
                }
                case "list" -> {
                    var names = current.list(player);
                    if (names.isEmpty()) player.sendMessage(Text.translatable("zb.debug.kit.empty"), false);
                    else {
                        player.sendMessage(Text.translatable("zb.debug.kit.list"), false);
                        for (String name : names) player.sendMessage(Text.translatable("zb.debug.kit.entry", name), false);
                    }
                    yield Command.SINGLE_SUCCESS;
                }
                case "load" -> {
                    if (!current.load(context.getSource().getServer(), player, first)) {
                        player.sendMessage(Text.translatable("zb.debug.kit.missing", first), false);
                        yield 0;
                    }
                    player.sendMessage(Text.translatable("zb.debug.kit.loaded", first), false);
                    yield Command.SINGLE_SUCCESS;
                }
                case "rename" -> {
                    boolean renamed = current.rename(player, first, second);
                    player.sendMessage(Text.translatable(renamed ? "zb.debug.kit.renamed" : "zb.debug.kit.rename_failed", first, second), false);
                    yield renamed ? Command.SINGLE_SUCCESS : 0;
                }
                case "delete" -> {
                    boolean deleted = current.delete(player, first);
                    player.sendMessage(Text.translatable(deleted ? "zb.debug.kit.deleted" : "zb.debug.kit.missing", first), false);
                    yield deleted ? Command.SINGLE_SUCCESS : 0;
                }
                default -> 0;
            };
        } catch (Exception failure) {
            LOGGER.error("PL kit command failed for {}", player.getGameProfile().getName(), failure);
            player.sendMessage(Text.translatable("zb.debug.kit.error"), false);
            return 0;
        }
    }

    private void saveResult(CompletedMatch result) {
        if (sharedStatistics != null) {
            sharedStatistics.recordSettlement(result.toSettlement("lab")).whenComplete((outcome, failure) -> {
                if (failure != null) LOGGER.error("Cannot write linked PL result {}", result.matchId(), failure);
                else LOGGER.info("Linked PL result {} ({})", result.matchId(), outcome);
            });
            return;
        }
        LocalResults store = results;
        resultWriter.execute(() -> {
            try {
                var outcome = store.save(result);
                if (outcome == LocalResults.Write.CONFLICT) LOGGER.error("Conflicting PL result {}", result.matchId());
                else LOGGER.info("Stored PL result {} ({})", result.matchId(), outcome);
            } catch (SQLException failure) {
                LOGGER.error("Cannot write PL result {}", result.matchId(), failure);
            }
        });
    }

    private ActionResult rightClick(LoadoutModule loadout, net.minecraft.entity.player.PlayerEntity player, Hand hand) {
        if (!(player instanceof ServerPlayerEntity serverPlayer) || hand != Hand.MAIN_HAND || match == null) {
            return ActionResult.PASS;
        }
        if (match.isWaiting(serverPlayer) && loadout.isExit(player.getMainHandStack())) {
            match.leaveWaiting(serverPlayer);
            return ActionResult.SUCCESS;
        }
        if (match.canUseShop(serverPlayer) && (knives.guard(serverPlayer) || rangedSkills.use(serverPlayer) || playerPerks.toggle(serverPlayer))) return ActionResult.CONSUME;
        return guns.rightClick(serverPlayer) ? ActionResult.SUCCESS : ActionResult.PASS;
    }
}
