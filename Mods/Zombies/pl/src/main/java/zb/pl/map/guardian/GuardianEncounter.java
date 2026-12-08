package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.map.ArenaTerrain;
import zb.pl.map.LabFloor;
import zb.pl.map.LabLava;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.MatchNotices;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** The R30 encounter supervises guardians, sea-level transitions and temporary world objects. */
public final class GuardianEncounter {
    static final String TAG = "zb.pl.guardian_encounter";
    private static final String LAB = "zb.zombie.guardian.";
    static final Vec3d BACKGROUND_BOLT = new Vec3d(300.5, 110, 120.5);

    private final ServerWorld world;
    private final LabFloor floor;
    private final GuardianTerrain terrain;
    private final GuardianPulseVisuals pulseVisuals;
    private final LavaSeaPlumes plumes;
    private final CrimsonShockwave shockwaves;
    private final CrimsonMissiles missiles;
    private final SuspenseGuardians suspense;
    private final WarpedAttract attract;
    private final WarpedTwilight twilight;
    private final RecedingGuardians receding;
    private final WarpedEclipse eclipse;
    private final WarpedLabyrinth labyrinth;
    private final GuardianInterplay interplay;
    private final GuardianLasers lasers;
    private final GuardianShields shields;
    private final LavaSeaMusic music;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final IntSupplier gunPercent;
    private final BiConsumer<Integer, Boolean> spawnBlazes;
    private final Runnable clearBlazes;
    private final Runnable expireDowned;
    private final BooleanSupplier lowerDowned;
    private long nextDownCheck = -1;
    private final Set<Entity> parts = new HashSet<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final List<GuardianFighter> fighters = new ArrayList<>();
    private BlockPos crimsonSite;
    private final GuardianEye eye;
    private LavaTransition transition;
    private LavaRecession recession;
    private PairedGuardianPlan pairedPlan;
    private Phase state = Phase.IDLE;
    private int phaseIndex;
    private int ticks;
    private boolean warnedMovement;

    private enum Phase { IDLE, WARNING, BATTLE, SINK, TRANSITION, FINISHED }

    public GuardianEncounter(ServerWorld world, ArenaTerrain map, LabFloor floor, LabLava lava, GunModule guns, MatchEconomy economy,
                             PowerupModule powerups, IntSupplier gunPercent, MapHazardDamage hazardDamage,
                             BiConsumer<Integer, Boolean> spawnBlazes, Runnable clearBlazes, Runnable expireDowned, BooleanSupplier lowerDowned) {
        this.world = world;
        this.floor = floor;
        this.terrain = new GuardianTerrain(world, map);
        this.plumes = new LavaSeaPlumes(world, terrain::randomSite);
        this.pulseVisuals = new GuardianPulseVisuals(world, this::add);
        this.shockwaves = new CrimsonShockwave(world, pulseVisuals, this::removePart);
        this.missiles = new CrimsonMissiles(world, this::add, this::removePart);
        this.suspense = new SuspenseGuardians(world, terrain, guns, powerups, gunPercent,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.SUSPENSE_BEAM, player, tenths),
                id -> kills.merge(id, 1, Integer::sum), this::add, this::removePart);
        this.attract = new WarpedAttract(pulseVisuals, this::removePart);
        this.twilight = new WarpedTwilight(world,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.TWILIGHT_BEAM, player, tenths),
                this::add, this::removePart);
        this.receding = new RecedingGuardians(world, terrain, pulseVisuals,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.SUSPENSE_BEAM, player, tenths), this::add, this::removePart);
        this.eclipse = new WarpedEclipse(world, terrain, guns, gunPercent,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.ECLIPSE, player, tenths),
                id -> kills.merge(id, 1, Integer::sum), this::add, this::removePart);
        this.labyrinth = new WarpedLabyrinth(world, terrain, guns, gunPercent,
                id -> kills.merge(id, 1, Integer::sum), this::add, this::removePart);
        this.interplay = new GuardianInterplay(world, this::add, this::removePart);
        this.lasers = new GuardianLasers(world, terrain, pulseVisuals,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.WARPED_LASER, player, tenths));
        this.shields = new GuardianShields(world, pulseVisuals);
        this.music = new LavaSeaMusic(world);
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.gunPercent = gunPercent;
        this.eye = new GuardianEye(world, lava::recentlyScorched,
                (player, tenths) -> hazardDamage.hit(MapHazardDamage.Hazard.GUARDIAN_EYE, player, tenths),
                this::add, this::removePart, this::lightning, TAG);
        this.spawnBlazes = spawnBlazes;
        this.clearBlazes = clearBlazes;
        this.expireDowned = expireDowned;
        this.lowerDowned = lowerDowned;
    }

    public void start() {
        if (state != Phase.IDLE) throw new IllegalStateException("PL guardian encounter has already started");
        floor.suspend();
        terrain.prepare();
        title("floor.title.1", 80);
        soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
        state = Phase.WARNING;
        ticks = 0;
        phaseIndex = 0;
        warnedMovement = false;
    }

    public void tick(List<ServerPlayerEntity> active) {
        plumes.tick(state == Phase.BATTLE ? phaseIndex : -1);
        if (!active()) return;
        // The previous layer's scheduled check can run before the next layer lowers on the same beat.
        if (nextDownCheck >= 0 && world.getTime() >= nextDownCheck) lowerDownedNow();
        ticks++;
        music.tick();
        eye.tick(active);
        shockwaves.tick(active);
        missiles.tick(active);
        suspense.tick(active);
        attract.tick(active);
        twilight.tick(active);
        terrain.settlePlatformBreaks();
        lasers.tick(active);
        shields.tick();
        boolean combatPhase = state == Phase.BATTLE || state == Phase.SINK;
        eclipse.tick(active, combatPhase);
        labyrinth.tick(combatPhase);
        switch (state) {
            case WARNING -> tickOpening();
            case BATTLE -> tickBattle(active);
            case SINK -> tickSink();
            case TRANSITION -> tickTransition(active);
            default -> { }
        }
    }

    public boolean active() { return state != Phase.IDLE && state != Phase.FINISHED; }
    public boolean finished() { return state == Phase.FINISHED; }

    public int alive() {
        return (int) fighters.stream().filter(fighter -> !fighter.defeated()).count() + suspense.alive() + receding.alive();
    }

    public int kills(UUID id) { return kills.getOrDefault(id, 0); }
    public void join(ServerPlayerEntity player) { music.join(player); }

    public boolean slash(ServerPlayerEntity player, Entity target) {
        for (var fighter : fighters) {
            if (fighter.body() != target) continue;
            hit(fighter, player, null, null);
            return true;
        }
        return suspense.slash(player, target) || eclipse.slash(player, target) || labyrinth.slash(player, target);
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    public void matchEnded() {
        nextDownCheck = -1;
        shields.clear();
        lasers.clear();
        receding.clear(false);
        labyrinth.clear();
        eclipse.clear();
        suspense.clear();
        twilight.clear();
    }

    public void restoreLake() { terrain.restoreLake(); }

    public void leaveRound() {
        List.copyOf(fighters).forEach(fighter -> {
            if (!fighter.defeated()) finishFighterDeath(fighter, null);
        });
        resetEncounter();
        restoreLake();
    }

    public void stop() {
        resetEncounter();
        kills.clear();
    }

    private void resetEncounter() {
        clearBattle();
        plumes.clear();
        suspense.reset();
        terrain.stop();
        music.stop();
        phaseIndex = 0;
        state = Phase.IDLE;
        ticks = 0;
    }

    private void tickOpening() {
        switch (ticks) {
            case 60 -> {
                chat("floor.tellraw.1");
                soundAudience(SoundEvents.ENTITY_ELDER_GUARDIAN_AMBIENT, 10, 1);
            }
            case 200 -> {
                terrain.reveal();
                soundAudience(SoundEvents.BLOCK_LAVA_EXTINGUISH, 10, 0);
                music.start();
                title("floor.title.0", 80);
                soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
                crimsonSite = terrain.openingPlatforms();
            }
            case 220 -> chat("floor.tellraw.0");
            case 400 -> {
                terrain.flood();
                soundAudience(SoundEvents.BLOCK_LAVA_EXTINGUISH, 10, 0);
            }
            case 440 -> beginFight();
        }
        if (ticks >= 200 && ticks < 400 && ticks % 10 == 0) terrain.outlineOpeningPlatforms();
    }

    private void tickBattle(List<ServerPlayerEntity> active) {
        if (phaseIndex == 2 && ticks == 60) {
            soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
            chat("interplay.tellraw.0");
        }
        fighters.forEach(fighter -> fighter.tick(active));
        boolean spent = fighters.stream().allMatch(GuardianFighter::spent);
        if (pairedPlan != null && !tickPairedPlan(active, spent)) return;
        if (!spent || phaseIndex < 2 && fighters.stream().anyMatch(fighter -> !fighter.soloCooldownFinished())) return;
        if (phaseIndex == 4) {
            clearBattle();
            terrain.stop();
            terrain.restoreLake();
            music.stop();
            state = Phase.FINISHED;
            return;
        }
        state = Phase.SINK;
        ticks = 0;
    }

    private boolean tickPairedPlan(List<ServerPlayerEntity> active, boolean spent) {
        if (spent && pairedPlan.readyToSink()) return true;
        if (fighters.stream().anyMatch(fighter -> !fighter.surfaced())) return false;
        interplay.tick(fighters.getFirst(), fighters.getLast());
        var beat = pairedPlan.tick(fighters.stream().anyMatch(GuardianFighter::traveling), spent, suspense.canSummon(phaseIndex));
        if (beat == null) return false;
        fighters.getFirst().begin(beat.crimson(), active);
        fighters.getLast().begin(beat.warped(), active);
        if (beat.extraTwilight()) twilight.battle(phaseIndex);
        if (beat.curse()) labyrinth.curse(active);
        return false;
    }

    private void tickSink() {
        for (var fighter : fighters) fighter.sink(ticks);
        if (ticks == 40) interplay.clear();
        if (ticks < 60) return;
        clearFighters();
        if (phaseIndex < 2) {
            recession = new LavaRecession(terrain, receding, phaseIndex, new LavaRecession.Effects(
                    () -> tideWarning(false), this::lavaSound, this::cueBlazes, twilight::recession,
                    this::lowerWarning, this::lowerDownedNow));
        } else {
            transition = new LavaTransition(terrain, phaseIndex, new LavaTransition.RiseEffects(
                    () -> tideWarning(true), this::lavaSound, expireDowned,
                    () -> cueBlazes(phaseIndex == 2 ? 4 : 5)));
        }
        title("floor.title.2", 60);
        chat("floor.tellraw.2");
        soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
        if (phaseIndex != 1) cueBlazes(phaseIndex == 3 ? 5 : phaseIndex == 2 ? 4 : 3);
        if (phaseIndex == 3) eye.clear();
        state = Phase.TRANSITION;
        ticks = 0;
    }

    private void tickTransition(List<ServerPlayerEntity> active) {
        if (recession != null) {
            if (!recession.tick(ticks, active)) return;
            receding.clear(true);
            recession = null;
        } else {
            transition.tick(ticks, active);
            twilight.transition(phaseIndex, ticks);
            if (ticks < transition.duration()) return;
            transition = null;
        }
        clearBlazes.run();
        int previousBattle = phaseIndex++;
        // The first rise drops before the guardians enter, and the second recession drops after entry.
        if (previousBattle == 2) dropPlatformAmmo();
        beginFight();
        if (previousBattle == 1) dropPlatformAmmo();
    }

    private void dropPlatformAmmo() {
        var site = terrain.randomPlatformBlock();
        if (site != null) powerups.drop(Powerup.MAXAMMO, site.add(0, 2, 0), false);
    }

    private void warnMoving() {
        if (warnedMovement) return;
        warnedMovement = true;
        chat("move.tellraw.0");
        soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
    }

    private void lowerDownedNow() {
        nextDownCheck = lowerDowned.getAsBoolean() ? world.getTime() + 10 : -1;
    }

    private void lowerWarning() {
        chat("suspense.tellraw.1");
        soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
    }

    private void tideWarning(boolean rising) {
        title("floor.title.0", 80);
        chat(rising ? "floor.tellraw.4" : "floor.tellraw.3");
        soundAudience(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 10, 1);
    }

    private void lavaSound() {
        for (var player : world.getPlayers()) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLOCK_LAVA_EXTINGUISH,
                    SoundCategory.RECORDS, 10, 0);
        }
    }

    private void cueBlazes(int count) {
        spawnBlazes.accept(count, phaseIndex == 0);
        soundAudience(SoundEvents.ENTITY_BLAZE_DEATH, 2, 0);
    }

    private void beginFight() {
        if (phaseIndex == 2 || phaseIndex == 3) twilight.clear();
        state = Phase.BATTLE;
        ticks = 0;
        pairedPlan = phaseIndex == 2 || phaseIndex == 3 ? new PairedGuardianPlan(phaseIndex) : null;
        boolean crimson = phaseIndex != 1;
        boolean warped = phaseIndex >= 1;
        int initial = switch (phaseIndex) {
            case 0, 1 -> 100_000;
            case 2 -> 66_666;
            case 3 -> 33_333;
            default -> 5_000;
        };
        int lower = switch (phaseIndex) {
            case 0, 1 -> 67_999;
            case 2 -> 33_999;
            case 3 -> 2_999;
            default -> 0;
        };
        if (phaseIndex < 2) {
            lightning(BACKGROUND_BOLT);
            lightning(BACKGROUND_BOLT);
            announceSpawn(warped, "zb.zombie.spawn");
        }
        var positions = terrain.sampleSites(2);
        if (crimson) spawn(false, initial, lower, phaseIndex == 0 ? crimsonSite : positions.getFirst());
        if (warped) spawn(true, initial, lower, positions.getLast());
        if (phaseIndex >= 2) {
            announceSpawn(false, "zb.zombie.spawn.0");
            announceSpawn(true, "zb.zombie.spawn.0");
            for (int strike = 0; strike < 4; strike++) lightning(BACKGROUND_BOLT);
        }
        if (phaseIndex == 1) eye.start();
    }

    private void spawn(boolean warped, int initial, int lower, BlockPos site) {
        int authoredLevel = switch (phaseIndex) {
            case 1, 3 -> 87;
            case 2 -> 83;
            default -> 91;
        };
        Vec3d spawnPosition = Vec3d.ofBottomCenter(site.withY(authoredLevel - (phaseIndex == 0 ? 5 : 4)));
        var fighter = new GuardianFighter(world, spawnPosition, warped, phaseIndex, initial, lower, TAG, this::add, shockwaves, attract,
                missiles, suspense, twilight, eclipse, labyrinth, lasers, shields, terrain, pulseVisuals, this::warnMoving);
        fighters.add(fighter);
        GravityVortices.anchor(fighter.body(), true);
        guns.trackBoss(fighter.body(), (player, gun, hit) -> hit(fighter, player, gun, hit),
                GuardianFighter.MAX_HEALTH, fighter.armor(), false, fighter::health, GunModule.TargetShape.STANDARD);
        guns.gunResistance(fighter.body(), 100);
    }

    private void announceSpawn(boolean warped, String key) {
        var name = Text.translatable(warped ? "zb.zombie.name.warpedguardian" : "zb.zombie.name.crimsonguardian");
        var notice = Text.translatable(key, name).withColor(warped ? 0x008b8b : 0xdc143c);
        world.getPlayers().forEach(player -> player.sendMessage(notice, false));
    }

    private void hit(GuardianFighter fighter, ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
        var mob = fighter.body();
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        if (fighter.shielded()) {
            if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
            shields.hurtCue(mob, fighter.warped());
            if (player != null) shields.deflect(mob, player);
            return;
        }
        if (!fighter.hittable()) return;
        int damage = gun == null ? fighter.armor().reduce(60)
                : gun.healthDamage(fighter.armor(), gunPercent.getAsInt(), critical, 150);
        shields.hurtCue(mob, fighter.warped());
        if (!fighter.hurt(damage)) return;
        int gold = gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold();
        if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
        CombatFeedback.reward(economy, player, powerups.gold(gold), critical, gun);
        CombatFeedback.hurt(world, mob, player, gun);
        if (fighter.defeated()) finishFighterDeath(fighter, player);
    }

    private void finishFighterDeath(GuardianFighter fighter, ServerPlayerEntity player) {
            var mob = fighter.body();
            var death = mob.getPos();
            for (int strike = 0; strike < 3; strike++) lightning(death, false);
            pulseVisuals.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), death, 10, 0);
            for (var kind : List.of(ParticleTypes.END_ROD, ParticleTypes.FLAME, ParticleTypes.SOUL_FIRE_FLAME)) {
                pulseVisuals.particle(kind, death.add(0, 1, 0), 100, 0, 0.3);
            }
            if (player != null) {
                kills.merge(player.getUuid(), 1, Integer::sum);
                var message = Text.translatable("zb.zombie.killed", player.getDisplayName(), mob.getName());
                world.getPlayers().forEach(viewer -> viewer.sendMessage(message, false));
            }
            remove(fighter);
    }

    private void clearBattle() {
        nextDownCheck = -1;
        clearFighters();
        labyrinth.clear();
        eclipse.clear();
        eye.clear();
        twilight.clear();
        parts.forEach(Entity::discard);
        parts.clear();
        transition = null;
        recession = null;
        receding.clear(false);
        pairedPlan = null;
    }

    private void clearFighters() {
        shields.clear();
        lasers.clear();
        interplay.clear();
        eclipse.cancelOrb();
        labyrinth.clearFlight();
        shockwaves.clear();
        missiles.clear();
        suspense.clear();
        attract.clear();
        fighters.forEach(this::remove);
        fighters.clear();
    }

    private void remove(GuardianFighter fighter) {
        guns.untrack(fighter.body());
        GuardianPulseVisuals.untrack(fighter.body());
        parts.remove(fighter.body());
        parts.remove(fighter.bar());
        fighter.clear();
    }

    private void title(String subtitle, int time) {
        for (var player : world.getPlayers()) MatchNotices.titleThenSubtitle(player, Text.translatable(LAB + "title.fire"),
                Text.translatable(LAB + subtitle), time, 0);
    }

    private void chat(String text) {
        world.getPlayers().forEach(player -> player.sendMessage(Text.translatable(LAB + text), false));
    }

    private void soundAudience(SoundEvent sound, float volume, float pitch) {
        world.getPlayers().forEach(player -> player.playSoundToPlayer(sound, SoundCategory.RECORDS, volume, pitch));
    }

    private void lightning(Vec3d at) { lightning(at, true); }

    private void lightning(Vec3d at, boolean cosmetic) {
        var flash = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (flash == null) return;
        flash.setCosmetic(cosmetic);
        flash.setPosition(at);
        world.spawnEntity(flash);
    }

    private void removePart(Entity entity) {
        parts.remove(entity);
        entity.discard();
    }

    private void add(Entity entity) {
        parts.add(entity);
        entity.addCommandTag(TAG);
        world.spawnEntity(entity);
    }
}
