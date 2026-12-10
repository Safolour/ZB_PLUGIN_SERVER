package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.map.temperature.HeatModel;
import zb.pl.mob.CombatMobs;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.weapon.GunModule;

/** First shield stage: three meteor sweeps, two ash waves, the Apostle and one bomb. */
final class FirelordNeutralization {
    private enum Stage { IDLE, METEORS, MELTERS, SUICIDES, APOSTLE, PREPARE_BOMB, BOMB, DONE }
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final CombatMobs mobs;
    private final HeatModel heat;
    private final FirelordShelter shelter;
    private final NeutralizationMeteors meteors;
    private final FirelordReinforcements reinforcements;
    private final AshApostle apostle;
    private final NeutralizationGhast ghast;
    private final NeutralizationBomb bomb;
    private final List<MobEntity> landed = new ArrayList<>();
    private Stage stage = Stage.IDLE;
    private int age, firstLanded, waveCount, pendingHeat;
    private boolean apostleSpawned;

    FirelordNeutralization(ServerWorld world, FirelordVisuals visuals, CombatMobs mobs, FirelordShelter shelter,
                           SkillDamage.Sink immediateDamage, SkillDamage.Sink queuedSkillDamage,
                           HeatModel heat, GunModule guns, MatchEconomy economy,
                           PowerupModule powerups, Consumer<UUID> kills) {
        this.world = world;
        this.visuals = visuals;
        this.mobs = mobs;
        this.heat = heat;
        this.shelter = shelter;
        meteors = new NeutralizationMeteors(world, visuals, shelter, immediateDamage);
        reinforcements = new FirelordReinforcements(world, visuals, FirelordReinforcements.Pace.ORIGINAL);
        apostle = new AshApostle(world, visuals, shelter, immediateDamage, heat, guns, economy, powerups, kills);
        ghast = new NeutralizationGhast(world, visuals, shelter, guns, queuedSkillDamage, (at, amount) -> {
            mobs.neutralizationImpact(at, amount, shelter::protects);
            apostle.ghastImpact(at, amount);
        });
        bomb = new NeutralizationBomb(world, visuals, ghast, shelter, queuedSkillDamage);
    }

    void begin() { change(Stage.METEORS); }

    boolean active() { return stage != Stage.IDLE && stage != Stage.DONE; }
    boolean done() { return stage == Stage.DONE; }
    void stopAttacks() { ghast.stopAttacks(); }
    int alive() { return (ghast.present() ? 1 : 0) + apostle.alive(); }
    boolean slash(ServerPlayerEntity player, Entity entity) { return ghast.slash(entity) || apostle.slash(player, entity); }
    NeutralizationGhast ghast() { return ghast; }
    NeutralizationBomb bomb() { return bomb; }

    void clearElites() { apostle.clear(); }

    void clearApostleCastDisplays() { apostle.clearCastDisplays(); }

    void tick(List<ServerPlayerEntity> players, boolean eclipseRanged, boolean patrolMovement) {
        if (stage == Stage.IDLE) return;
        if (pendingHeat > 0 && --pendingHeat == 0) heat.raise(3);
        // Eclipse adds a movement beat. The chase takes over movement and leaves the attack clock running.
        int movementBeats = !patrolMovement || stage == Stage.PREPARE_BOMB ? 0 : stage == Stage.DONE && eclipseRanged ? 2 : 1;
        ghast.tick(players, stage != Stage.BOMB, movementBeats);
        shelter.tick();
        meteors.tick(players);
        if (stage != Stage.APOSTLE) apostle.tick(players, 0, false);
        if (!active()) return;
        age++;
        switch (stage) {
            case METEORS -> {
                if (age == 1 || age == 151 || age == 301) warn(visuals);
                if (age == 97 || age == 247 || age == 397) heat.raise(3);
                if (age == 300) ghast.spawn();
                meteors.schedule((age - 1) % 150 + 1);
                if (age == 450) startWave(Stage.MELTERS);
            }
            case MELTERS, SUICIDES -> tickWave();
            case APOSTLE -> {
                reinforcements.tick((index, at) -> {
                    apostle.land(at);
                    apostleSpawned = true;
                });
                apostle.tick(players, age, reinforcements.pending());
                if (age >= 537) startBomb();
                else if (apostleSpawned && !apostle.live()) change(Stage.PREPARE_BOMB);
            }
            case PREPARE_BOMB -> { if (age >= 18) startBomb(); }
            case BOMB -> {
                if (bomb.tick(players)) {
                    pendingHeat = 20;
                    meteors.clear();
                    change(Stage.DONE);
                }
            }
            default -> { }
        }
    }

    void clear() {
        bomb.clear();
        ghast.clear();
        meteors.clear();
        apostle.clear();
        reinforcements.clear();
        landed.clear();
        pendingHeat = waveCount = 0;
        apostleSpawned = false;
        change(Stage.IDLE);
    }

    static void warn(FirelordVisuals visuals) {
        visuals.warning(Text.translatable("zb.zombie.firelord.3.0"), Text.translatable("zb.zombie.firelord.3.2"), 60);
        visuals.warningChime();
    }

    private void startWave(Stage next) {
        change(next);
        landed.clear();
        if (next == Stage.MELTERS) {
            waveCount = world.getRandom().nextBetween(10, 14);
            for (var player : world.getPlayers()) if (FirelordArena.inArena(player)) {
                player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 2, 0);
                player.playSoundToPlayer(SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.HOSTILE, 2, 0);
                player.playSoundToPlayer(SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.HOSTILE, 2, 2);
                player.playSoundToPlayer(SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.HOSTILE, 2, 1);
            }
            visuals.chat(Text.translatable("zb.zombie.firelord.5", Text.literal("25").formatted(Formatting.YELLOW)));
        }
        reinforcements.begin(next == Stage.APOSTLE ? 7 : waveCount, trail(next), position -> true);
    }

    private static FirelordReinforcements.Trail trail(Stage stage) {
        return stage == Stage.SUICIDES ? FirelordReinforcements.Trail.SMOKE : FirelordReinforcements.Trail.ASH;
    }

    private void tickWave() {
        String variant = stage == Stage.MELTERS ? "nether/ashes/melt_zombie/0" : "nether/ashes/suicide_zombie/0";
        reinforcements.tick((index, at) -> {
            if (firstLanded == 0) {
                firstLanded = age;
                ghast.warnWaveLanding();
            }
            landed.add(mobs.spawnEncounterMob(variant, at));
            reinforcements.ashLandingCue(at, trail(stage));
        });
        landed.removeIf(mob -> !mob.isAlive() || mob.isRemoved());
        boolean cleared = firstLanded > 0 && !reinforcements.pending() && landed.isEmpty();
        boolean expired = firstLanded > 0 && age - firstLanded >= 500;
        if (stage == Stage.MELTERS) {
            if (cleared || expired) startWave(Stage.SUICIDES);
        } else if (cleared) {
            startWave(Stage.APOSTLE);
        } else if (firstLanded > 0 && age - firstLanded == 500) {
            landed.forEach(mobs::armAshSuicide);
        }
    }

    private void startBomb() {
        change(Stage.BOMB);
        reinforcements.clear();
        bomb.start(NeutralizationBomb.Release.NEUTRALIZATION);
    }

    private void change(Stage next) {
        stage = next;
        age = firstLanded = 0;
    }
}
