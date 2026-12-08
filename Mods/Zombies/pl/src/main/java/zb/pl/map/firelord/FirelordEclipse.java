package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.map.firelord.FirelordArena.EclipseStation;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;

/** P3's eclipse cast, persistent orbs and independently timed tracking meteors. */
final class FirelordEclipse {
    enum FighterEvent { NONE, FIRST_LAUNCH, REPEAT_LAUNCH }
    private enum Cast { IDLE, WAITING, FLYING, CHARGING }
    private static final Text RED_SCREEN = MatchNotices.screenTransition(MatchNotices.Transition.NOISE, 0xe20000);
    private final ServerWorld world;
    private final FirelordArena arena;
    private final FirelordVisuals visuals;
    private final FirelordProjectiles projectiles;
    private final NeutralizationMeteors meteors;
    private final List<Orb> orbs = new ArrayList<>();
    private final List<Integer> meteorClocks = new ArrayList<>();
    private Cast cast = Cast.IDLE;
    private EclipseStation nextStation = EclipseStation.PORTAL;
    private Team team;
    private boolean first;
    private int clock;
    private long witherAt = -1;

    FirelordEclipse(ServerWorld world, FirelordArena arena, FirelordVisuals visuals, FirelordProjectiles projectiles,
                    FirelordShelter shelter, SkillDamage.Sink meteorDamage) {
        this.world = world;
        this.arena = arena;
        this.visuals = visuals;
        this.projectiles = projectiles;
        meteors = new NeutralizationMeteors(world, visuals, shelter, meteorDamage);
    }

    void start(ZombieEntity body) {
        first = true;
        change(Cast.WAITING);
        body.setAiDisabled(true);
        body.setVelocity(Vec3d.ZERO);
    }

    boolean busy() { return cast != Cast.IDLE; }
    boolean flying() { return cast == Cast.FLYING; }
    boolean waiting() { return cast == Cast.WAITING; }

    boolean repeat(ZombieEntity body, List<ServerPlayerEntity> active, Consumer<Vec3d> depart) {
        if (busy()) return false;
        first = false;
        return depart(body, active, depart);
    }

    FighterEvent tickFighter(ZombieEntity body, List<ServerPlayerEntity> active, Consumer<Vec3d> depart) {
        ++clock;
        if (cast == Cast.WAITING && clock >= 130) depart(body, active, depart);
        if (cast != Cast.CHARGING || clock < 45) return FighterEvent.NONE;
        launch(body);
        return first ? FighterEvent.FIRST_LAUNCH : FighterEvent.REPEAT_LAUNCH;
    }

    void tickEffects(List<ServerPlayerEntity> active) {
        if (witherAt >= 0 && world.getTime() >= witherAt) {
            witherAt = -1;
            for (var player : active) {
                if (isAdventurer(player)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 100, 2, false, false));
                }
            }
        }
        orbs.removeIf(orb -> orb.tick(active));
        meteors.tick(active);
    }

    void tickMeteorClocks(List<ServerPlayerEntity> active) {
        for (int index = meteorClocks.size() - 1; index >= 0; index--) {
            int age = meteorClocks.get(index) + 1;
            if (age == 700) meteorWarning();
            if (age >= 745 && (age - 745) % 15 == 0) active.stream()
                    .filter(FirelordEclipse::isAdventurer).filter(FirelordArena::inArena)
                    .forEach(player -> meteors.target(player.getPos()));
            if (age >= 1000) meteorClocks.remove(index);
            else meteorClocks.set(index, age);
        }
    }

    void land(ZombieEntity body) {
        var position = body.getPos();
        var heading = nextStation.aim.subtract(body.getEyePos());
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(heading.z, heading.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(heading.y, heading.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        body.setYaw(yaw);
        body.setPitch(pitch);
        body.setHeadYaw(yaw);
        body.setBodyYaw(yaw);
        body.setAiDisabled(true);
        body.setVelocity(Vec3d.ZERO);
        body.setGlowing(true);
        var board = world.getScoreboard();
        team = board.getTeam("pl_firelord_eclipse");
        if (team == null) team = board.addTeam("pl_firelord_eclipse");
        team.setColor(Formatting.RED);
        board.addScoreHolderToTeam(body.getNameForScoreboard(), team);
        var target = Text.translatable("zb.zombie.firelord.1." + nextStation.targetLabel);
        visuals.warning(Text.translatable("zb.zombie.firelord.1.0", target), Text.translatable("zb.zombie.firelord.1", target), 100);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, SoundCategory.HOSTILE, position, 2, 0.7f);
        visuals.warningChime();
        queueMeteors();
        change(Cast.CHARGING);
    }

    void queueMeteors() { meteorClocks.add(0); }
    void stopQueuingMeteors() { meteorClocks.clear(); }

    void purify(List<ServerPlayerEntity> active) {
        orbs.removeIf(orb -> {
            if (++orb.purifications < 3) return false;
            orb.lightning(orb.at, active);
            orb.bolt(orb.at);
            orb.explode(orb.at);
            return true;
        });
    }

    void clear() {
        clearGlow();
        meteorClocks.clear();
        meteors.clear();
        orbs.forEach(Orb::clear);
        orbs.clear();
        witherAt = -1;
        nextStation = EclipseStation.PORTAL;
        change(Cast.IDLE);
    }

    private boolean depart(ZombieEntity body, List<ServerPlayerEntity> active, Consumer<Vec3d> depart) {
        var landing = arena.eclipseLanding(nextStation, active);
        if (landing == null) return false;
        var from = body.getPos().add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, from, 50, 25, 0.5, 0.8, 0.5, 0.08);
        PlParticles.otherLevels(world, ParticleTypes.ASH, from, 80, 40, 0.5, 0.8, 0.5, 0.08);
        visuals.sound(SoundEvents.ITEM_SHIELD_BREAK.value(), SoundCategory.HOSTILE, from, 2, 0.7f);
        change(Cast.FLYING);
        depart.accept(landing);
        return true;
    }

    private void launch(ZombieEntity body) {
        var from = body.getPos().add(0, 1.6, 0);
        orbs.add(new Orb(from, FirelordProjectiles.direction(body.getYaw(), body.getPitch())));
        nextStation = nextStation.next();
        visuals.sound(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, body.getPos(), 1.5f, 2);
        visuals.sound(SoundEvents.ITEM_TOTEM_USE, SoundCategory.HOSTILE, body.getPos(), 1.5f, 0);
        visuals.sound(SoundEvents.ENTITY_ALLAY_HURT, SoundCategory.HOSTILE, body.getPos(), 1.5f, 0);
        body.setAiDisabled(false);
        body.setGlowing(false);
        clearGlow();
        change(Cast.IDLE);
    }

    private static boolean isAdventurer(ServerPlayerEntity player) {
        return player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    private void meteorWarning() {
        visuals.warning(Text.translatable("zb.zombie.firelord.3"), Text.translatable("zb.zombie.firelord.3.1"), 60);
        visuals.warningChime();
    }

    private void clearGlow() {
        if (team != null) world.getScoreboard().removeTeam(team);
        team = null;
    }

    private void change(Cast next) {
        cast = next;
        clock = 0;
    }

    private final class Orb {
        private static final List<Block> LAYERS = List.of(Blocks.OCHRE_FROGLIGHT, Blocks.WHITE_STAINED_GLASS,
                Blocks.YELLOW_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.RED_STAINED_GLASS);
        private final List<BlockDisplayEntity> layers = new ArrayList<>(6);
        private final Vec3d heading;
        private Vec3d at;
        private int descent;
        private int age, purifications;
        private boolean falling, showedRed;

        Orb(Vec3d at, Vec3d heading) {
            this.at = at;
            this.heading = heading;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            // Position-relative cues use the location at the start of this beat.
            var origin = at;
            if (++age >= 20) projectiles.eclipseFlames(origin, active);
            PlParticles.otherLevels(world, ParticleTypes.DRIPPING_LAVA, origin, 8, 4, 0.8, 0.8, 0.8, 0);
            if (age == 1) spawn();
            if (age > 240) age = 121;
            applyPose(FirelordVisuals.CLIPS.eclipse()[age - 1]);
            if (!falling) {
                at = at.add(heading.multiply(0.2));
                if (MathHelper.floor(at.y * 1000) >= 111750) apex(origin);
            }
            if (!falling) return false;
            descent = Math.min(500, descent + 20);
            int height = MathHelper.floor(at.y * 1000) - descent;
            at = new Vec3d(at.x, height * 0.001, at.z);
            if (height <= 98350) lightning(origin, active);
            if (height > 91350) return false;
            explode(origin);
            return true;
        }

        private void spawn() {
            for (int index = 0; index < LAYERS.size(); index++) {
                var display = visuals.block(at, LAYERS.get(index).getDefaultState(),
                        new AffineTransformation(null, null, new Vector3f(), null), index != 3);
                var transform = (DisplayTransform) display;
                transform.zb$viewRange(48);
                if (index >= 4) {
                    display.setGlowing(true);
                    transform.zb$glow(0xff4000);
                }
                layers.add(display);
            }
        }

        private void applyPose(float[][] poses) {
            for (int index = 0; index < layers.size(); index++) {
                var display = layers.get(index);
                display.setPosition(at);
                var pose = poses[index];
                var transform = new AffineTransformation(new Vector3f(pose[0], pose[1], pose[2]),
                        new Quaternionf(pose[6], pose[7], pose[8], pose[9]).normalize(), new Vector3f(pose[3], pose[4], pose[5]),
                        new Quaternionf(pose[10], pose[11], pose[12], pose[13]).normalize());
                ((DisplayTransform) display).zb$transform(transform);
            }
        }

        private void apex(Vec3d origin) {
            falling = true;
            visuals.sound(SoundEvents.BLOCK_BELL_USE, SoundCategory.HOSTILE, origin, 2, 0);
            visuals.sound(SoundEvents.AMBIENT_NETHER_WASTES_MOOD.value(), SoundCategory.HOSTILE, origin, 2, 0);
            visuals.sound(SoundEvents.AMBIENT_CAVE.value(), SoundCategory.HOSTILE, origin, 1.5f, 1);
            visuals.sound(SoundEvents.ITEM_TOTEM_USE, SoundCategory.HOSTILE, origin, 2, 0);
        }

        private void redscreen(List<ServerPlayerEntity> active) {
            if (showedRed) return;
            showedRed = true;
            witherAt = world.getTime() + 12;
            for (var player : active) {
                if (isAdventurer(player)) MatchNotices.directTitle(player, RED_SCREEN, null, 40, 0, 30);
            }
        }

        private void lightning(Vec3d origin, List<ServerPlayerEntity> active) {
            redscreen(active);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, origin, 3, 1, 2, 1, 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, origin, -1, visuals.fewerChance(1), 2, 1, 2, 0);
            bolt(origin);
            bolt(origin);
            visuals.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, origin, 2, 0);
        }

        private void bolt(Vec3d origin) {
            var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (bolt == null) return;
            bolt.setPosition(origin);
            world.spawnEntity(bolt);
        }

        private void explode(Vec3d origin) {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, origin, 10, 5, 2, 2, 2, 0);
            clear();
        }

        void clear() { layers.forEach(visuals::remove); }
    }
}
