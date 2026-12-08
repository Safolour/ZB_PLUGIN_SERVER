package zb.pl.lifecycle;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.perk.PerkCatalog;
import zb.pl.powerup.Powerup;
import zb.pl.weapon.Gun;
import zb.pl.weapon.KnifeModule;
import zb.pl.weapon.RangedSkill;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameMode;
import zb.pl.economy.MatchEconomy;
import zb.pl.match.MatchLifecycle;
import zb.pl.match.MatchEligibility;
import zb.pl.match.MatchMultipliers;
import zb.pl.map.AttributePanel;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.equipment.LoadoutModule;
import zb.pl.map.PortalLabMap;
import zb.pl.map.CoreDoor;
import zb.pl.map.LabFloor;
import zb.pl.map.monhan.Monhan;
import zb.pl.map.temperature.TemperatureModule;
import zb.pl.map.PracticeTarget;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.Puncher;
import zb.pl.weapon.RangedSkills;
import zb.pl.player.MapHazardDamage;
import zb.pl.player.PlayerRecovery;
import zb.pl.player.PlayerMotion;
import zb.pl.player.PlayerAbsorption;
import zb.pl.player.SkillDamage;
import zb.pl.player.QueuedSkillDamage;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.MatchSidebar;
import zb.pl.presentation.MatchResultDisplay;
import zb.pl.round.RoundModule;
import zb.pl.result.CompletedMatch;
import zb.pl.shop.WallShops;
import zb.pl.shop.ArmorShop;
import zb.pl.shop.UpgradeMachine;
import zb.pl.shop.PerkVending;
import zb.pl.perk.PerkCombat;
import zb.pl.perk.PlayerPerks;
import zb.pl.shop.lucky.LuckyChest;
import zb.pl.powerup.PowerupModule;
import zb.pl.equipment.ArmorModule;
import zb.pl.debug.DebugMenu;
import zb.pl.presentation.CombatFeedback;

/** Adapts match state to Minecraft connections, player state and presentation. */
public final class MatchModule {
    private final MatchLifecycle lifecycle;
    private final MatchEligibility eligibility;
    private final AttributePanel attributes;
    private final boolean standalone;
    private MatchMultipliers combatMultipliers = MatchMultipliers.STANDARD;
    private final MinecraftServer server;
    private final PortalLabMap map;
    private final CoreDoor coreDoor;
    private final TemperatureModule temperature;
    private final LabFloor floor;
    private final ElementalReactions elements;
    private final QueuedSkillDamage skillHits;
    private final MapHazardDamage mapHazardDamage;
    private final DamageSource immediateHitFeedback;
    private final MatchEconomy economy;
    private final LoadoutModule loadout;
    private final GunModule guns;
    private final KnifeModule knives;
    private final Puncher puncher;
    private final RangedSkills rangedSkills;
    private final PracticeTarget practice;
    private final RoundModule rounds;
    private final PlayerRecovery recovery;
    private final PowerupModule powerups;
    private final WallShops wallShops;
    private final ArmorModule armor;
    private final ArmorShop armorShop;
    private final UpgradeMachine upgradeMachine;
    private final Monhan monhan;
    private final LuckyChest luckyChest;
    private final PlayerPerks playerPerks;
    private final PerkVending perkVending;
    private final PerkCombat perkCombat;
    private final Consumer<CompletedMatch> saveResult;
    private final Consumer<ServerPlayerEntity> exitRoom;
    private final Map<UUID, String> enrolled = new LinkedHashMap<>();
    private UUID matchId;
    private final MatchSidebar sidebar;
    private final Scoreboard board;
    private final Team waitingTeam;
    private final Team gameTeam;

    public MatchModule(MinecraftServer server, PortalLabMap map, MatchEconomy economy, LoadoutModule loadout,
                       GunModule guns, PracticeTarget practice, RoundModule rounds, PlayerRecovery recovery,
                       Consumer<CompletedMatch> saveResult, WallShops wallShops, ArmorModule armor, ArmorShop armorShop,
                       KnifeModule knives, Puncher puncher, RangedSkills rangedSkills, UpgradeMachine upgradeMachine, Monhan monhan, LuckyChest luckyChest, PlayerPerks playerPerks,
                       PerkVending perkVending, PerkCombat perkCombat, PowerupModule powerups, CoreDoor coreDoor, TemperatureModule temperature,
                       LabFloor floor, ElementalReactions elements, QueuedSkillDamage skillHits, MapHazardDamage mapHazardDamage, Consumer<ServerPlayerEntity> exitRoom,
                       AttributePanel attributes, boolean cheats, boolean manualStart, boolean standalone) {
        this.server = server;
        this.attributes = attributes;
        this.standalone = standalone;
        var rules = PortalLabMap.MATCH_RULES;
        if (standalone) {
            rules = rules.withCapacity(server.getPlayerManager().getMaxPlayerCount());
        } else if (cheats) {
            rules = rules.withCapacity(Integer.MAX_VALUE);
        }
        lifecycle = new MatchLifecycle(rules, manualStart);
        eligibility = new MatchEligibility(cheats);
        guns.matchDamage(() -> combatMultipliers.damage());
        immediateHitFeedback = new DamageSource(server.getOverworld().getDamageSources().generic().getTypeRegistryEntry());
        this.map = map;
        this.coreDoor = coreDoor;
        this.temperature = temperature;
        this.floor = floor;
        this.elements = elements;
        this.skillHits = skillHits;
        this.mapHazardDamage = mapHazardDamage;
        this.economy = economy;
        this.loadout = loadout;
        this.guns = guns;
        this.knives = knives;
        this.puncher = puncher;
        this.rangedSkills = rangedSkills;
        this.practice = practice;
        this.rounds = rounds;
        this.recovery = recovery;
        this.saveResult = saveResult;
        this.exitRoom = exitRoom;
        this.wallShops = wallShops;
        this.armor = armor;
        this.armorShop = armorShop;
        this.upgradeMachine = upgradeMachine;
        this.monhan = monhan;
        this.luckyChest = luckyChest;
        this.playerPerks = playerPerks;
        this.perkVending = perkVending;
        this.perkCombat = perkCombat;
        this.powerups = powerups;
        board = server.getScoreboard();
        sidebar = new MatchSidebar(board, lifecycle.capacity(), standalone);
        waitingTeam = createTeam("waitlobby.player");
        gameTeam = createTeam("game.player");
        gameTeam.setShowFriendlyInvisibles(false);
        restoreWaitingArena();
    }

    public void joined(ServerPlayerEntity player) {
        switch (lifecycle.join(player.getUuid())) {
            case WAITING -> {
                prepareArrival(player, waitingTeam, GameMode.ADVENTURE);
                PlayerRecovery.clearCombatEffects(player);
                loadout.waiting(player);
                guns.starter(player, Gun.PRACTICE);
                practice.show();
                attributes.show();
                MatchNotices.welcome(player);
                apply(lifecycle.waitingArrival());
                sidebar.waitState(lifecycle.waitingPlayers(), lifecycle.countdown());
                var count = Text.literal(Integer.toString(lifecycle.waitingPlayers())).formatted(Formatting.AQUA);
                var notice = standalone
                        ? Text.translatableWithFallback("zb.waitlobby.tellraw.join_standalone",
                                "%1$s§e加入了游戏（§r%2$s§e）！§r", playerName(player), count)
                        : Text.translatable("zb.waitlobby.tellraw.2", playerName(player), count,
                                Text.literal(lifecycle.capacity() == Integer.MAX_VALUE ? "∞" : Integer.toString(lifecycle.capacity()))
                                        .formatted(Formatting.AQUA));
                players().broadcast(notice, false);
            }
            case RESUMING -> {
                board.addScoreHolderToTeam(player.getNameForScoreboard(), gameTeam);
                recovery.rejoin(player);
                rounds.playerArrived(player);
                sidebar.gameState(lifecycle, economy, recovery);
            }
            case RETURNING -> {
                players().broadcast(Text.translatable("zb.multiplayer.1", Text.literal(player.getGameProfile().getName()).formatted(Formatting.GRAY)), false);
                prepareArrival(player, gameTeam, GameMode.SPECTATOR);
                recovery.rejoinForNextRound(player);
                rounds.playerArrived(player);
                sidebar.gameState(lifecycle, economy, recovery);
            }
            case SPECTATOR -> {
                prepareArrival(player, gameTeam, GameMode.SPECTATOR);
                player.getInventory().clear();
                rounds.playerArrived(player);
                players().broadcast(Text.translatable("zb.mainlobby.spectator.4", playerName(player)), false);
            }
            case FULL -> player.networkHandler.disconnect(Text.translatable("zb.mainlobby.npc.tellraw2"));
        }
    }

    public void disconnected(ServerPlayerEntity player) {
        mapHazardDamage.clear(player);
        skillHits.clear(player);
        UUID id = player.getUuid();
        boolean waited = lifecycle.isWaiting(id);
        boolean played = lifecycle.isPresent(id);
        guns.releaseDream(id);
        if (played && lifecycle.phase() == MatchLifecycle.Phase.RUNNING) {
            recovery.eliminate(player, null, players().getPlayerList().stream().filter(other -> other != player).toList());
        }
        if (waited) removeWaiting(id);
        else apply(lifecycle.leave(id));
        guns.clearInput(id);
        knives.clear(player);
        recovery.disconnect(player);
        rounds.playerLeft(player);
        monhan.leave(player);
        if (played && lifecycle.phase() == MatchLifecycle.Phase.RUNNING) {
            sidebar.gameState(lifecycle, economy, recovery);
            players().getPlayerList().stream().filter(other -> other != player).forEach(other ->
                    other.sendMessage(Text.translatable("zb.multiplayer.0", Text.literal(player.getGameProfile().getName()).formatted(Formatting.GRAY)), false));
        }
        var team = board.getScoreHolderTeam(player.getNameForScoreboard());
        if (team == waitingTeam || team == gameTeam) board.removeScoreHolderFromTeam(player.getNameForScoreboard(), team);
    }

    public boolean isWaiting(ServerPlayerEntity player) {
        return lifecycle.isWaiting(player.getUuid());
    }

    public int capacity() { return lifecycle.capacity(); }

    public int start(ServerPlayerEntity requester) {
        if (requester != null && !isWaiting(requester)) return 0;
        var started = lifecycle.startNow();
        if (started == null) return 0;
        apply(started);
        return 1;
    }

    public void privilegedCommand() {
        if (eligibility.privilegedCommand(lifecycle.phase() == MatchLifecycle.Phase.RUNNING)) {
            announceIneligibleOnce();
        }
    }

    public int debugRound(ServerPlayerEntity player, int target) {
        if (!debugAvailable(player)) return 0;
        if (!powerupsClearAndJump(target)) {
            player.sendMessage(Text.translatable("zb.debug.round.invalid", Integer.toString(target)).formatted(Formatting.RED), false);
            return 0;
        }
        players().broadcast(Text.translatable("zb.debug.round.changed", Integer.toString(target)).formatted(Formatting.YELLOW), false);
        return 1;
    }

    private boolean powerupsClearAndJump(int target) {
        var plan = rounds.jumpToRound(target, this::announceRound);
        if (!plan) return false;
        powerups.clearDrops();
        return true;
    }

    public int debugGold(ServerPlayerEntity player, int amount) {
        if (!debugAvailable(player) || !economy.hasAccount(player.getUuid())) return 0;
        try {
            economy.award(player.getUuid(), amount);
            if (amount > 0) CombatFeedback.showReward(player, amount, null);
            sidebar.participants(lifecycle, economy, recovery);
            return 1;
        } catch (ArithmeticException overflow) {
            player.sendMessage(Text.translatable("zb.debug.gold.limit").formatted(Formatting.RED), false);
            return 0;
        }
    }

    public int debugMenu(ServerPlayerEntity player, String page, int index, String id) {
        if (!debugAvailable(player)) return 0;
        switch (page) {
            case "", "items", "guns", "perks", "skills", "powers", "melee" -> DebugMenu.show(player, page);
            case "clearhand" -> {
                if (!canUseShop(player)) return 0;
                clearDebugHeldSlot(player);
            }
            case "clearperks" -> {
                if (!canUseShop(player)) return 0;
                playerPerks.clearItems(player);
            }
            case "freeze" -> player.sendMessage(Text.translatable("zb.debug.round.tellraw." +
                    (rounds.toggleWaveClock() ? "1" : "2")), false);
            case "restart" -> {
                if (!rounds.restartRound(this::announceRound)) return 0;
            }
            case "reset" -> {
                if (!canUseShop(player)) return 0;
                guns.clearEcho(player);
                knives.clear(player);
                playerPerks.clear(player);
                loadout.combat(player);
                guns.starter(player, Gun.PISTOL);
            }
            case "gun" -> grantDebugGun(player, id);
            case "function" -> grantDebugFunction(player, index);
            case "perk" -> grantDebugPerk(player, id, index <= 0 ? 1 : index);
            case "skill" -> grantDebugSkill(player, id);
            case "power" -> dropDebugPowerup(player, id);
            case "knife" -> grantDebugMelee(player, "ultimate".equals(id));
            case "puncher" -> {
                if (!canUseShop(player)) return 0;
                clearDebugHeldSlot(player);
                puncher.equipSelected(player, "ultimate".equals(id));
            }
            case "ammo" -> guns.refillAll(player);
            case "gold" -> { return debugGold(player, 1_000_000); }
            case "clear" -> rounds.debugClearMobs();
            default -> { return 0; }
        }
        return 1;
    }

    public boolean preventDrop(ServerPlayerEntity player, net.minecraft.item.ItemStack stack) {
        UUID id = player.getUuid();
        return (lifecycle.isWaiting(id) || lifecycle.isParticipant(id)) && Gun.of(stack) != null;
    }

    private boolean debugAvailable(ServerPlayerEntity player) {
        return player != null && lifecycle.phase() == MatchLifecycle.Phase.RUNNING;
    }

    private void grantDebugGun(ServerPlayerEntity player, String id) {
        Gun gun = Gun.named(id);
        if (gun == null || !canUseShop(player)) return;
        clearDebugHeldSlot(player);
        guns.equip(player, player.getInventory().getSelectedSlot(), gun);
    }

    private void grantDebugFunction(ServerPlayerEntity player, int threshold) {
        if (!canUseShop(player)) return;
        clearDebugHeldSlot(player);
        guns.equipFunction(player, player.getInventory().getSelectedSlot(), threshold);
    }

    private void grantDebugPerk(ServerPlayerEntity player, String id, int level) {
        var perk = PerkCatalog.named(id);
        if (perk == null || !canUseShop(player)) return;
        int slot = playerPerks.slot(player, perk);
        if (slot >= 0) {
            if (id.equals("extra_health") && PlayerPerks.level(player, id) < level) playerPerks.equip(player, slot, perk, level);
            else player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
        } else if (!PlayerPerks.carries(player, id) && (slot = playerPerks.free(player)) >= 0) {
            playerPerks.equip(player, slot, perk, id.equals("extra_health") ? level : 1);
        } else player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }

    private void grantDebugSkill(ServerPlayerEntity player, String id) {
        var skill = RangedSkill.named(id);
        if (skill == null) return;
        if (skill == null || !canUseShop(player)) return;
        clearDebugHeldSlot(player);
        rangedSkills.equip(player, player.getInventory().getSelectedSlot(), skill);
    }

    private void dropDebugPowerup(ServerPlayerEntity player, String id) {
        for (Powerup powerup : Powerup.values()) if (powerup.id.equals(id)) {
            powerups.drop(powerup, player.getPos(), false);
            return;
        }
    }

    private void grantDebugMelee(ServerPlayerEntity player, boolean upgraded) {
        if (!canUseShop(player)) return;
        clearDebugHeldSlot(player);
        player.getInventory().setStack(player.getInventory().getSelectedSlot(), KnifeModule.item());
        if (upgraded) knives.upgrade(player);
    }

    private void clearDebugHeldSlot(ServerPlayerEntity player) {
        int slot = player.getInventory().getSelectedSlot();
        if (RangedSkill.of(player.getMainHandStack()) == RangedSkill.ECHO) guns.clearEcho(player);
        if (KnifeModule.isKnife(player.getMainHandStack())) knives.clear(player);
        boolean perk = PerkCatalog.held(player.getMainHandStack()) != null;
        guns.forgetSlot(player, slot);
        player.getInventory().setStack(slot, net.minecraft.item.ItemStack.EMPTY);
        if (perk) playerPerks.refresh(player);
    }

    private Text eligibilityNotice(MatchEligibility.Reason reason) {
        Text message = switch (reason) {
            case CHEATS -> Text.translatableWithFallback("zb.pl.unranked.cheats", "由于本局启用了管理员权限，成绩不计入统计。");
            case ATTRIBUTES -> Text.translatableWithFallback("zb.mainlobby.setting.attribute_modifier.warning.tellraw",
                    "本局游戏将不计入胜场与通关时间！\n");
            case PRIVILEGED_COMMAND -> Text.translatableWithFallback("zb.pl.unranked.privileged_command",
                    "由于本局使用了高级指令，成绩不计入统计。");
        };
        return message.copy().formatted(Formatting.RED);
    }

    private void announceIneligibleOnce() {
        var reason = eligibility.announceOnce();
        if (reason != null) players().broadcast(eligibilityNotice(reason), false);
    }

    public float incoming(float amount) { return amount * combatMultipliers.incomingPercent() / 100.0f; }

    private boolean saveSettlement(boolean won, int round) {
        if (!eligibility.eligible()) {
            announceIneligibleOnce();
            return false;
        }
        var results = enrolled.entrySet().stream().map(entry -> completedPlayer(entry.getKey(), entry.getValue())).toList();
        saveResult.accept(new CompletedMatch(matchId, Instant.now(), won, round, Math.max(1L, lifecycle.elapsedTicks() * 50L), results));
        return true;
    }

    public MatchLifecycle.Phase phase() {
        return lifecycle.phase();
    }

    public void leaveWaiting(ServerPlayerEntity player) {
        if (!isWaiting(player)) return;
        players().getPlayerList().stream().filter(this::isWaiting).forEach(other ->
                other.sendMessage(Text.translatable("zb.waitlobby.tellraw.3", playerName(player)), false));
        removeWaiting(player.getUuid());
        exitRoom.accept(player);
    }

    private void removeWaiting(UUID player) {
        apply(lifecycle.leave(player));
        guns.removePlayer(player);
        sidebar.waitState(lifecycle.waitingPlayers(), lifecycle.countdown());
    }

    public int participantCount() { return enrolled.size(); }

    public int onlineParticipants() {
        return (int) players().getPlayerList().stream().filter(this::participating).count();
    }

    public boolean hasDeadParticipant() {
        return players().getPlayerList().stream().anyMatch(player -> recovery.state(player.getUuid()) == PlayerRecovery.State.DEAD);
    }

    public void reviveParticipants() {
        if (lifecycle.phase() != MatchLifecycle.Phase.RUNNING) return;
        for (var player : players().getPlayerList()) {
            var state = recovery.state(player.getUuid());
            if (state == PlayerRecovery.State.DEAD) map.enter(player);
            if (state == PlayerRecovery.State.DEAD || state == PlayerRecovery.State.DOWNED) recovery.recover(player);
        }
    }

    public int livingParticipantsNear(Vec3d at) {
        return (int) players().getPlayerList().stream()
                .filter(player -> player.getWorld() == server.getOverworld() && player.squaredDistanceTo(at) <= 80 * 80)
                .filter(player -> {
                    var state = recovery.state(player.getUuid());
                    return state == PlayerRecovery.State.ACTIVE || state == PlayerRecovery.State.DOWNED;
                }).count();
    }
    public boolean participating(ServerPlayerEntity player) { return lifecycle.isParticipant(player.getUuid()); }

    public void downThenEliminate(ServerPlayerEntity player, Text cause) {
        applyForcedDown(player, cause, true);
    }

    public void applyForcedDown(ServerPlayerEntity player, Text cause) {
        applyForcedDown(player, cause, false);
    }

    private void applyForcedDown(ServerPlayerEntity player, Text cause, boolean eliminateImmediately) {
        if (!participating(player) || player.isSpectator() || lifecycle.phase() != MatchLifecycle.Phase.RUNNING) return;
        var audience = players().getPlayerList();
        if (recovery.state(player.getUuid()) == PlayerRecovery.State.DOWNED) {
            recovery.die(player, audience);
        } else if (recovery.active(player)) {
            guns.releaseDream(player.getUuid());
            recovery.downWithCause(player, cause, audience);
            knives.clear(player);
            guns.clearInput(player.getUuid());
            if (eliminateImmediately) recovery.die(player, audience);
        }
    }

    /** When a lava rise finishes, only players who were already downed bleed out. */
    public void expireDownedParticipants() {
        if (lifecycle.phase() != MatchLifecycle.Phase.RUNNING) return;
        var online = players().getPlayerList();
        for (var player : online) recovery.die(player, online);
    }

    public boolean lowerDownedDuringTide() {
        return lifecycle.phase() == MatchLifecycle.Phase.RUNNING && recovery.lowerDownedDuringTide(players().getPlayerList());
    }

    public void eliminate(ServerPlayerEntity player, Text cause) {
        if (lifecycle.phase() != MatchLifecycle.Phase.RUNNING || !participating(player)) return;
        guns.releaseDream(player.getUuid());
        recovery.eliminate(player, cause, players().getPlayerList());
        knives.clear(player);
        guns.clearInput(player.getUuid());
    }

    public void returnFromCore(ServerPlayerEntity player, Vec3d destination) {
        recovery.relocate(player, destination, 0, 0);
        if (canUseShop(player)) {
            player.setVelocity(0, 0, 1);
            player.velocityModified = true;
        }
    }

    public void moveArena(ServerPlayerEntity player, int offsetX) { recovery.relocate(player, offsetX); }

    public void moveShops(int offsetX) {
        wallShops.moveArena(offsetX);
        armorShop.moveArena(offsetX);
        upgradeMachine.moveArena(offsetX);
        monhan.moveArena(offsetX);
        perkVending.moveArena(offsetX);
    }

    public boolean canUseShop(ServerPlayerEntity player) {
        return lifecycle.phase() == MatchLifecycle.Phase.RUNNING && participating(player) && recovery.active(player) && !player.isSpectator();
    }

    public void leftClick(ServerPlayerEntity player) {
        if (canUseShop(player)) perkCombat.leftClick(player);
    }

    public void terminalClick(ServerPlayerEntity player, String attempt, int cell) {
        if (canUseShop(player)) rounds.terminalClick(player, attempt, cell);
    }

    public boolean lockInventory(ServerPlayerEntity player) {
        if (player.isCreative() || player.isSpectator()) return false;
        return isWaiting(player) || canUseShop(player);
    }

    public boolean allowsDamage(ServerPlayerEntity player) { return canUseShop(player); }

    public boolean isDamageFeedback(DamageSource source) { return source == immediateHitFeedback; }

    public boolean acceptNativeDamage(ServerPlayerEntity player, DamageSource source, float amount) {
        if (!canUseShop(player) || player.isCreative()) return false;
        if (isDamageFeedback(source)) return true;
        if (source.isOf(MapHazardDamage.DROPSHIP_BOMB_TYPE) || source.isIn(DamageTypeTags.BYPASSES_RESISTANCE)
                || source.isIn(DamageTypeTags.BYPASSES_EFFECTS)) return false;
        mapHazardDamage.accept(player, source, amount);
        return true;
    }

    private void settleMapHazardDamage(ServerPlayerEntity player, int tenths, Text cause) {
        if (!canUseShop(player) || player.isCreative() || recovery.consumeDamageGrace(player)) return;
        if (rounds.sheltersNativeDamage(player) && rounds.shelterHit(player, tenths)) return;
        applySkillDamage(player, tenths, cause);
    }

    /** Mega TNT uses the authored 60% of maximum HP, irrespective of defenses and room multipliers. */
    public void hitDropshipBomb(ServerPlayerEntity player) {
        if (!canUseShop(player) || player.isCreative() || recovery.consumeDamageGrace(player)) return;
        int damage = MathHelper.floor(player.getMaxHealth() * 60.0);
        int available = MathHelper.floor(player.getHealth() * 100.0) + MathHelper.floor(player.getAbsorptionAmount() * 100.0);
        if (damage >= available) applyForcedDown(player, MapHazardDamage.DROPSHIP_BOMB_CAUSE);
        else mapHazardDamage.hitDropshipBomb(player, damage);
    }

    private void applyEnvironmentalDamage(ServerPlayerEntity player) {
        applyHealthDamage(player, 10, null);
        if (canUseShop(player)) player.damage(player.getWorld(), immediateHitFeedback, 1);
    }

    /** Direct red-health chip from each rainbow pellet, before its separate vanilla hit. */
    public void chipRedHealth(ServerPlayerEntity player, int tenths) {
        if (!canUseShop(player)) return;
        double before = (int) (player.getHealth() * 100_000.0) * 0.00001;
        player.setHealth((float) Math.max(1, before - incoming(tenths) * 0.1));
    }

    public void applySkillDamage(ServerPlayerEntity player, int tenths, Text cause) {
        int result = SkillDamage.afterDefenses(tenths, armor.grade(player.getUuid()), knives.guarding(player),
                PerkCombat.defense(player, guns), combatMultipliers.incomingPercent());
        applyHealthDamage(player, result, cause);
    }

    /** Debits authored immediate damage, then plays its separate vanilla hit through HurtTime. */
    public void applyImmediateSkillDamage(ServerPlayerEntity player, int tenths, Text cause) {
        if (!canUseShop(player)) return;
        applySkillDamage(player, tenths, cause);
        if (canUseShop(player)) {
            var world = player.getWorld();
            player.damage(world, immediateHitFeedback, 1);
        }
    }

    public boolean applyQueuedSkillDamage(ServerPlayerEntity player, int tenths, Text cause) {
        if (!canUseShop(player) || player.isCreative()) return true;
        // The original returns before clearing the pending value when revive protection is consumed.
        if (recovery.consumeDamageGrace(player)) return false;
        if (!rounds.shelterHit(player, tenths)) applyImmediateSkillDamage(player, tenths, cause);
        return true;
    }

    private void applyHealthDamage(ServerPlayerEntity player, int tenths, Text cause) {
        if (!canUseShop(player) || player.isCreative() || !SkillDamage.debit(player, tenths)) return;
        applyForcedDown(player, cause);
    }

    private void floorContact(ServerPlayerEntity player, LabFloor.Contact contact) {
        LabFloor.Phase phase = contact.phase();
        floor.contactEffects(player, phase, rounds.status().round() == 40);
        if (phase == LabFloor.Phase.WARPED) player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.SLOWNESS, 60, 1));
        else if (phase == LabFloor.Phase.ASHES) player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.WITHER, 60, 1));
        FireElement element = FireElement.valueOf(phase.name());
        elements.applyToPlayer(player, element, false);
        if (contact.rotation() > 0) {
            var random = player.getWorld().getRandom();
            int rotation = contact.rotation();
            PlayerMotion.look(player, player.getYaw() + random.nextBetween(-rotation, rotation),
                    player.getPitch() + random.nextBetween(-rotation, rotation));
        }
        var source = switch (phase) {
            case CRIMSON -> MapHazardDamage.Hazard.FLOOR_CRIMSON;
            case WARPED -> MapHazardDamage.Hazard.FLOOR_WARPED;
            case ASHES -> MapHazardDamage.Hazard.FLOOR_ASHES;
            case SPIRIT -> MapHazardDamage.Hazard.FLOOR_SPIRIT;
            case IDLE -> throw new IllegalArgumentException("No idle floor damage");
        };
        mapHazardDamage.hit(source, player, contact.damage() * 10);
    }

    public boolean preventDeath(ServerPlayerEntity player, DamageSource damage) {
        if (lifecycle.phase() != MatchLifecycle.Phase.RUNNING || !recovery.active(player)) return false;
        guns.releaseDream(player.getUuid());
        recovery.down(player, damage, players().getPlayerList());
        knives.clear(player);
        guns.clearInput(player.getUuid());
        return true;
    }

    public void tick() {
        if (lifecycle.phase() == MatchLifecycle.Phase.WAITING) {
            for (var player : List.copyOf(players().getPlayerList())) {
                if (isWaiting(player) && !map.insideWaitingArea(player)) leaveWaiting(player);
            }
        }
        apply(lifecycle.tick());
        if (lifecycle.phase() == MatchLifecycle.Phase.FINISHING) rounds.tickAfterMatch();
        if (lifecycle.phase() == MatchLifecycle.Phase.RUNNING) {
            if (server.getOverworld().getTime() % 20 == 0) {
                players().getPlayerList().stream().filter(this::participating).forEach(PlayerAbsorption::decay);
            }
            recovery.tick(players().getPlayerList(), temperature.model().naturalHealing());
            var active = players().getPlayerList().stream().filter(player -> recovery.active(player) && player.isAlive()
                    && !player.isSpectator() && lifecycle.isParticipant(player.getUuid())).toList();
            if (active.isEmpty()) {
                if (recovery.hasPendingRescue()) return;
                defeat();
                return;
            }
            if (lifecycle.elapsedTicks() > 0) rounds.tick(active, this::announceRound, this::announceCompletedRound);
            mapHazardDamage.settle(players().getPlayerList(), this::settleMapHazardDamage);
            if (rounds.failed() || active.stream().allMatch(ServerPlayerEntity::isSpectator) && !recovery.hasPendingRescue()) {
                defeat();
                return;
            }
            if (lifecycle.phase() != MatchLifecycle.Phase.RUNNING) return;
            var status = rounds.status();
            var remainingActive = active.stream().filter(this::canUseShop).toList();
            powerups.tick(status.round(), remainingActive, players().getPlayerList());
            boolean duringGuardians = rounds.guardianEncounter();
            temperature.model().guardian(duringGuardians);
            int flames = duringGuardians ? rounds.guardianBlazes() : rounds.flames();
            temperature.tick(rounds.activeEnemies(), flames, rounds.guardianTargets(), remainingActive, this::applyEnvironmentalDamage);
            if (status.round() == 40) floor.tickFirelord(active, coreDoor.openedThisMatch(), rounds.firelordEscapePhase(), this::floorContact);
            else floor.tick(active, rounds.floorActors(), this::floorContact);
            elements.tickPlayers(active);
            skillHits.tick(remainingActive);
            monhan.tick();
            luckyChest.tick();
            wallShops.tickDisplays();
            wallShops.tickHints(remainingActive);
            playerPerks.tick(active);
            perkCombat.tick(status.round());
            Integer degrees = temperature.model().showsTemperature() ? temperature.model().temperature() : null;
            sidebar.round(status.round(), status.remaining(), degrees);
            sidebar.participants(lifecycle, economy, recovery);
            if (lifecycle.elapsedTicks() % 20 == 0) sidebar.clock(lifecycle.elapsedTicks());
        }
    }

    private void apply(MatchLifecycle.Event event) {
        if (event == null) return;
        switch (event) {
            case MatchLifecycle.Event.Countdown(int seconds) -> {
                sidebar.waitState(lifecycle.waitingPlayers(), seconds);
                players().getPlayerList().stream().filter(this::isWaiting).forEach(player -> MatchNotices.countdown(player, seconds));
            }
            case MatchLifecycle.Event.Cancelled() -> {
                sidebar.waitState(0, -1);
                practice.hide();
                attributes.reset();
            }
            case MatchLifecycle.Event.Finished() -> resetMatch();
            case MatchLifecycle.Event.Started(var participants) -> {
                combatMultipliers = attributes.values();
                eligibility.started(combatMultipliers);
                attributes.hide();
                practice.hide();
                rounds.restoreArena();
                coreDoor.start();
                wallShops.start();
                armorShop.start();
                upgradeMachine.start();
                monhan.start();
                luckyChest.start();
                perkVending.start();
                matchId = UUID.randomUUID();
                enrolled.clear();
                for (UUID id : participants) {
                    var player = players().getPlayer(id);
                    if (player == null) continue;
                    enrolled.put(id, player.getGameProfile().getName());
                    economy.open(id);
                    recovery.begin(player);
                    prepareArrival(player, gameTeam, GameMode.ADVENTURE);
                    loadout.combat(player);
                    guns.starter(player, Gun.PISTOL);
                    player.sendMessage(Text.translatable("zb.game.tellraw.start.0"), false);
                    player.sendMessage(Text.translatable("zb.game.tellraw.start.2"), false);
                }
                players().broadcast(Text.translatable("zb.game.tellraw.start.11",
                        Integer.toString(combatMultipliers.resistance()), Integer.toString(combatMultipliers.damage())), false);
                announceIneligibleOnce();
                sidebar.running(enrolled, lifecycle, economy, recovery);
                rounds.start(this::announceRound);
            }
        }
    }

    private void prepareArrival(ServerPlayerEntity player, Team team, GameMode mode) {
        MatchNotices.resetScene(player);
        board.addScoreHolderToTeam(player.getNameForScoreboard(), team);
        player.changeGameMode(mode);
        player.setExperienceLevel(0);
        player.setExperiencePoints(0);
        map.enter(player);
    }

    private void defeat() {
        int round = rounds.status().round();
        var online = List.copyOf(players().getPlayerList());
        guns.resetParadox();
        boolean escapeFailed = rounds.firelordEscapeFailed();
        for (var player : online) {
            if (escapeFailed && recovery.active(player) && player.interactionManager.getGameMode() == GameMode.ADVENTURE) {
                eliminate(player, null);
            } else {
                recovery.die(player, online);
            }
        }
        lifecycle.finish();
        rounds.matchEnded();
        skillHits.clear();
        mapHazardDamage.clear();
        rangedSkills.clear();
        puncher.clear();
        perkCombat.clear();
        for (var player : online) playerPerks.clear(player);
        elements.clearPlayers();
        powerups.clear();
        sidebar.gameState(lifecycle, economy, recovery);
        sidebar.ended();
        saveSettlement(false, round);
        for (var player : online) {
            UUID id = player.getUuid();
            MatchResultDisplay.defeat(player, round, lifecycle.elapsedTicks(), recovery.counts(id), guns.counts(id), rounds.kills(id), coreDoor.openedBy(id));
        }
    }

    private CompletedMatch.Player completedPlayer(UUID id, String playerName) {
        var lifeCounts = recovery.counts(id);
        var shotCounts = guns.counts(id);
        return new CompletedMatch.Player(id, playerName, rounds.kills(id), lifeCounts.saves(), lifeCounts.downs(), lifeCounts.deaths(),
                coreDoor.openedBy(id), rounds.repairs(id), shotCounts.shots(), shotCounts.hits(), shotCounts.headshots());
    }

    private void resetMatch() {
        for (var player : List.copyOf(players().getPlayerList())) {
            exitRoom.accept(player);
        }
        stopArena();
        enrolled.clear();
        matchId = null;
        combatMultipliers = MatchMultipliers.STANDARD;
        eligibility.reset();
        attributes.reset();
        economy.clear();
        guns.clearPlayers();
        lifecycle.reset();
        sidebar.waiting();
    }

    private void restoreWaitingArena() {
        rounds.restoreArena();
        // The lab floor and R40 breach share blocks with the core door. Restore the door last.
        coreDoor.reset();
    }

    private void stopArena() {
        guns.resetParadox();
        rounds.stop();
        powerups.clear();
        temperature.clear();
        wallShops.stop();
        armorShop.stop();
        upgradeMachine.stop();
        monhan.stop();
        luckyChest.stop();
        perkVending.stop();
        perkCombat.clear();
        armor.clear();
        recovery.clear();
        rangedSkills.clear();
        puncher.clear();
        elements.clear();
        skillHits.clear();
        mapHazardDamage.clear();
        restoreWaitingArena();
    }

    public void stop() {
        practice.hide();
        attributes.hide();
        stopArena();
        sidebar.stop();
        board.removeTeam(waitingTeam);
        board.removeTeam(gameTeam);
    }

    private void victory(int round) {
        guns.resetParadox();
        var online = List.copyOf(players().getPlayerList());
        for (var member : online) if (participating(member)) recovery.recover(member);
        lifecycle.finish(true);
        rounds.matchEnded();
        skillHits.clear();
        mapHazardDamage.clear();
        rangedSkills.clear();
        puncher.clear();
        perkCombat.clear();
        for (var player : online) playerPerks.clear(player);
        elements.clearPlayers();
        powerups.clear();
        sidebar.gameState(lifecycle, economy, recovery);
        sidebar.ended();
        sidebar.remainingEnemies(rounds.status().remaining());
        saveSettlement(true, round);
        for (var member : online) {
            UUID id = member.getUuid();
            MatchResultDisplay.victory(member, round, lifecycle.elapsedTicks(), recovery.counts(id), guns.counts(id), rounds.kills(id), coreDoor.openedBy(id));
        }
    }

    private void announceCompletedRound(int number) {
        if (number == 70) {
            victory(number);
            return;
        }
        for (var player : players().getPlayerList()) MatchResultDisplay.roundComplete(player, number, lifecycle.elapsedTicks());
    }

    private void announceRound(int number, boolean sound) {
        temperature.newRound(number);
        boolean showTitle = !rounds.preserveRoundTitle();
        for (var player : players().getPlayerList()) {
            var state = recovery.state(player.getUuid());
            if (state == PlayerRecovery.State.DOWNED || state == PlayerRecovery.State.DEAD) {
                recovery.recover(player);
                map.enter(player);
            }
            MatchNotices.round(player, number, sound, showTitle);
        }
    }

    private Team createTeam(String name) {
        var old = board.getTeam(name);
        if (old != null) board.removeTeam(old);
        var team = board.addTeam(name);
        team.setCollisionRule(AbstractTeam.CollisionRule.NEVER);
        team.setFriendlyFireAllowed(false);
        return team;
    }

    private PlayerManager players() { return server.getPlayerManager(); }

    private static Text playerName(ServerPlayerEntity player) {
        return Text.literal(player.getGameProfile().getName()).formatted(Formatting.WHITE);
    }
}
