package zb.pl.round;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import zb.pl.window.ArenaWindows;
import zb.pl.match.WaveClock;
import zb.pl.map.PortalStage;
import zb.pl.map.LabFloor;
import zb.pl.map.LabLava;
import zb.pl.map.NuclearBombEncounter;
import zb.pl.map.ObserverEyes;
import zb.pl.map.guardian.GuardianEncounter;
import zb.pl.map.firelord.FirelordEncounter;
import zb.pl.map.origin.OriginEncounter;
import zb.pl.mob.CombatMobs;
import zb.pl.weapon.GunModule;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupSchedule;

/** Drives authored waves. Stage modules and enemies own their respective behaviors. */
public final class RoundModule {
    public record Status(int round, int remaining) {}

    private final WaveCatalog catalog;
    private final ArenaWindows windows;
    private final PortalStage portal;
    private final LabFloor floor;
    private final LabLava lava;
    private final Runnable announceNether;
    private final CombatMobs mobs;
    private final GunModule guns;
    private final PowerupSchedule dropSchedule;
    private final GuardianEncounter guardians;
    private final FirelordEncounter firelord;
    private final NuclearBombEncounter nuclearBomb;
    private final ObserverEyes observerEyes;
    private final OriginEncounter origin;
    private final WaveSpawners spawners = new WaveSpawners(new Random());
    private final EnumSet<Powerup> pendingDrops = EnumSet.noneOf(Powerup.class);
    private WaveClock<WaveCatalog.Wave> clock;
    private int round;
    private boolean currentFinished;
    private boolean guardianStarted;
    private boolean wavesFrozen;

    public RoundModule(WaveCatalog catalog, ArenaWindows windows, PortalStage portal, LabFloor floor, LabLava lava,
                       Runnable announceNether, CombatMobs mobs, GunModule guns, PowerupSchedule dropSchedule, GuardianEncounter guardians, FirelordEncounter firelord,
                       NuclearBombEncounter nuclearBomb, ObserverEyes observerEyes, OriginEncounter origin) {
        this.catalog = catalog;
        this.windows = windows;
        this.portal = portal;
        this.floor = floor;
        this.lava = lava;
        this.announceNether = announceNether;
        this.mobs = mobs;
        this.guns = guns;
        this.dropSchedule = dropSchedule;
        this.guardians = guardians;
        this.firelord = firelord;
        this.nuclearBomb = nuclearBomb;
        this.observerEyes = observerEyes;
        this.origin = origin;
    }

    public void restoreArena() {
        guardians.restoreLake();
        floor.reset();
        windows.reset();
        portal.reset();
        firelord.restoreEscapeTerrain();
    }

    public void start(BiConsumer<Integer, Boolean> announceRound) {
        dropSchedule.reset();
        pendingDrops.clear();
        spawners.start(windows, portal);
        startRound(1, announceRound);
    }

    public boolean jumpToRound(int target, BiConsumer<Integer, Boolean> announceRound) {
        if (target < 1 || target > catalog.size() || !supported(catalog.round(target))) return false;
        // `/round` changes the round, not the match. Do not reset windows, shops, wallet,
        // active powerups, statistics or the entrance portal merely to re-seed the waves.
        guns.resetParadox();
        mobs.transitionRound();
        lava.clear();
        nuclearBomb.stop();
        observerEyes.clear();
        if (round == 30) guardians.leaveRound();
        if (round == 40) firelord.leaveRound();
        if (round == 70) origin.leaveRound();
        guardianStarted = false;
        wavesFrozen = false;
        pendingDrops.clear();
        portal.clearWarnings();
        floor.prepareJump(target);
        startRound(target, announceRound, true);
        return true;
    }

    public void tick(List<ServerPlayerEntity> active, BiConsumer<Integer, Boolean> announceRound, IntConsumer completedRound) {
        if (clock == null || active.isEmpty()) return;
        if (nuclearBomb.tick()) {
            active = active.stream().filter(player -> !player.isSpectator()).toList();
            if (active.isEmpty()) return;
        }
        if (observerEyes.present()) {
            observerEyes.tick(active, mobs.observerEnemyCount());
            active = active.stream().filter(player -> !player.isSpectator()).toList();
            if (active.isEmpty()) return;
        }
        lava.tick(round, firelordEscapePhase(), active);
        portal.tick();
        portal.constrainPlayers(active);
        var spawnOrigins = active;
        boolean wavesEndedBeforeTick = clock.complete();
        if (!wavesFrozen) clock.tick(wave -> spawnWave(wave, spawnOrigins));
        mobs.tick(active, round);
        windows.tick(active);
        guardians.tick(active);
        if (round == 40) firelord.tick(active);
        if (round == 70) {
            if (!wavesFrozen && clock.currentWave() == 0 && clock.remainingTicks() == 200) observerEyes.destroyForOrigin();
            origin.tick(active);
        }
        if (wavesFrozen) return;
        boolean wavesComplete = clock.complete() && mobs.alive() == 0 && !guns.dreamBlocksRound();
        if (round == 30 && wavesComplete && !guardianStarted) {
            // The empty final wave closes the schedule. The guardian can take over on the following tick.
            if (!wavesEndedBeforeTick) return;
            guardianStarted = true;
            guardians.start();
            return;
        }
        if (wavesComplete && !currentFinished && encounterFinished()) {
            currentFinished = true;
            if (round == 40 || round == 70 || catalog.round(round).wave().getFirst().complete() == 1) completedRound.accept(round);
            if (round < catalog.size() && supported(catalog.round(round + 1))) startRound(round + 1, announceRound);
        }
    }

    /** The return veil owns the title layer as R41 begins. Other round cues still play. */
    public boolean preserveRoundTitle() { return round == 41 && firelord.finished(); }

    public Status status() { return new Status(round, clock == null ? 0 : clock.unspawned() + mobs.alive() + guardians.alive() + firelord.alive() + origin.alive()); }
    public int activeEnemies() { return mobs.alive(); }
    public List<net.minecraft.entity.LivingEntity> floorActors() { return mobs.floorActors(); }
    public int flames() { return mobs.flames(); }
    public int kills(UUID player) { return mobs.kills(player) + guardians.kills(player) + firelord.kills(player) + origin.kills(player); }
    public boolean guardianEncounter() { return guardians.active(); }
    public int guardianBlazes() { return mobs.guardianBlazes(); }
    public int guardianTargets() { return guardianStarted ? guardians.alive() : 0; }
    public boolean firelordEscapePhase() { return round == 40 && firelord.escapePhase(); }
    public boolean sheltersNativeDamage(ServerPlayerEntity player) { return round == 40 && firelord.sheltersNativeDamage(player); }
    public boolean shelterHit(ServerPlayerEntity player, int tenths) { return shelterHit(player.getPos(), tenths); }
    public boolean shelterHit(Vec3d at, int tenths) { return round == 40 && firelord.shelterHit(at, tenths); }
    public void playerArrived(ServerPlayerEntity player) {
        guardians.join(player);
        firelord.join(player);
        if (round == 70) origin.join(player);
    }
    public void playerLeft(ServerPlayerEntity player) { firelord.leave(player); }

    public void onLoad(Entity entity) {
        guardians.onLoad(entity);
        firelord.onLoad(entity);
        nuclearBomb.onLoad(entity);
        observerEyes.onLoad(entity);
        origin.onLoad(entity);
    }
    public boolean slashEncounter(ServerPlayerEntity player, Entity target) {
        return guardians.slash(player, target) || firelord.slash(player, target) || origin.slash(player, target);
    }
    public boolean firelordEscapeFailed() { return round == 40 && firelord.failed(); }
    public boolean failed() { return firelordEscapeFailed() || round == 70 && origin.failed(); }

    public void matchEnded() {
        lava.clear();
        guardians.matchEnded();
        firelord.stopMusic();
        nuclearBomb.stop();
        observerEyes.clear();
        origin.matchEnded();
    }

    public void tickAfterMatch() { origin.tickAfterMatch(); }

    public boolean toggleWaveClock() {
        wavesFrozen = !wavesFrozen;
        return wavesFrozen;
    }

    public boolean restartRound(BiConsumer<Integer, Boolean> announceRound) {
        if (clock == null) return false;
        // The independent menu restart reinitializes the wave clock only.
        startRound(round, announceRound);
        return true;
    }

    public int debugClearMobs() {
        firelord.debugClear();
        return mobs.debugClearMobs();
    }

    public boolean use(ServerPlayerEntity player, Entity target, boolean plainInteraction) {
        return round == 40 && firelord.use(player, target, plainInteraction);
    }
    public boolean useBlock(ServerPlayerEntity player, BlockPos position) { return round == 40 && firelord.useBlock(player, position); }
    public boolean terminalClick(ServerPlayerEntity player, String token, int cell) {
        return round == 40 && firelord.terminalClick(player, token, cell);
    }
    public int repairs(UUID player) { return windows.repairs(player); }

    public void stop() {
        lava.clear();
        guardians.stop();
        firelord.stop();
        nuclearBomb.stop();
        observerEyes.clear();
        origin.stop();
        mobs.clear();
        guardianStarted = false;
        wavesFrozen = false;
        spawners.clear();
        pendingDrops.clear();
        clock = null;
        round = 0;
    }

    private boolean encounterFinished() {
        return switch (round) {
            case 30 -> guardians.finished();
            case 40 -> firelord.finished();
            case 70 -> origin.finished();
            default -> true;
        };
    }

    private void startRound(int number, BiConsumer<Integer, Boolean> announceRound) {
        startRound(number, announceRound, false);
    }

    private void startRound(int number, BiConsumer<Integer, Boolean> announceRound, boolean jumped) {
        WaveCatalog.Round plan = catalog.round(number);
        if (!supported(plan)) throw new IllegalStateException("No runtime support for PL round " + number);
        round = number;
        clock = new WaveClock<>(plan.wave());
        currentFinished = false;
        portal.enterRound(number, jumped);
        floor.round(number);
        announceRound.accept(round, plan.wave().getFirst().nostartsound() == 0);
        if (number == 24 || number == 29 || number == 34 || number == 39) portal.warnMagma();
    }

    private boolean supported(WaveCatalog.Round plan) {
        return plan.wave().stream().allMatch(wave -> (wave.extra() == 0 || plan.round() == 10 || plan.round() == 15 || plan.round() == 20 || plan.round() == 21 || plan.round() == 24 || plan.round() == 25 || plan.round() == 27 || plan.round() == 30 || plan.round() == 33 || plan.round() == 35 || plan.round() == 36 || plan.round() == 39 || plan.round() >= 40 && plan.round() <= 70) &&
                wave.mob().stream().filter(mob -> mob.spawnCount() > 0)
                        .allMatch(mob -> supportsLocation(mob.spawner()) && (mobs.supports(mob.id()) || NuclearBombEncounter.SPAWN.equals(mob.id()) || ObserverEyes.SPAWN.equals(mob.id())
                                || plan.round() == 40 && FirelordEncounter.SPAWN.equals(mob.id())
                                || plan.round() == 70 && OriginEncounter.SPAWN.equals(mob.id()))));
    }

    private static boolean supportsLocation(String spawner) {
        return "window".equals(spawner) || "portal".equals(spawner) || "window_and_portal".equals(spawner) || "giant".equals(spawner) || "magma".equals(spawner) || "laser".equals(spawner);
    }

    private void spawnWave(WaveCatalog.Wave wave, List<ServerPlayerEntity> active) {
        spawners.startWave();
        var playerPositions = active.stream().map(guns::waveOrigin).toList();
        if (((round == 15 || round == 25 || round == 35) && wave.extra() == 1) || (round == 30 && wave.wave() == 1)) portal.warnGiant();
        if (wave.extra() != 0) {
            switch (round) {
                case 21 -> {
                    if (wave.wave() == 1) announceNether.run();
                    if (wave.wave() == 8) portal.warnDropship(false);
                }
                case 24 -> portal.warnDropship(false);
                case 27, 33, 36, 39 -> portal.warnDropship(true);
                case 30 -> { if (wave.wave() == 4) portal.warnDropship(true); }
                default -> { }
            }
        }
        if (round == 40 && wave.wave() == 0) firelord.start();
        if (round == 70 && wave.wave() == 0) origin.start();
        if (round >= 41 && round <= 69 && wave.extra() != 0) {
            floor.laser((round - 41) % 5);
            if (round == 41 && wave.wave() == 0) firelord.initializePostEncounterDoor();
        }
        for (WaveCatalog.Mob group : wave.mob()) {
            if (round == 40 && FirelordEncounter.SPAWN.equals(group.id()) && group.spawnCount() > 0) {
                firelord.summon();
                continue;
            }
            if (round == 70 && OriginEncounter.SPAWN.equals(group.id()) && group.spawnCount() > 0) {
                origin.summon();
                continue;
            }
            if (ObserverEyes.SPAWN.equals(group.id()) && group.spawnCount() > 0) {
                var point = spawners.choose(group.spawner(), playerPositions);
                if (point != null) observerEyes.start(point.position);
                continue;
            }
            if (NuclearBombEncounter.SPAWN.equals(group.id()) && group.spawnCount() > 0) {
                nuclearBomb.start();
                continue;
            }
            for (int count = 0; count < group.spawnCount(); count++) {
                var point = group.id().startsWith("giant/") && group.spawner().equals("giant")
                        ? spawners.chooseGiant(playerPositions) : spawners.choose(group.spawner(), playerPositions);
                if (point != null) mobs.spawn(group.id(), point.position, point.window, point.exact());
            }
        }
        assignDrops(wave.wave());
    }

    private void assignDrops(int wave) {
        pendingDrops.addAll(dropSchedule.forWave(round, wave));
        pendingDrops.removeIf(effect -> mobs.assignDrop(effect, spawners.dropOrigin()));
    }
}
