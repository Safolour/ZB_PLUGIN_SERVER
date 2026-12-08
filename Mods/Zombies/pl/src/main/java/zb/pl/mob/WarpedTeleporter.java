package zb.pl.mob;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.map.PortalStage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The Warped Teleporter reacts to a hit once its own 41-beat cooldown has elapsed. */
final class WarpedTeleporter {
    private static final int REARM_BEAT = 41;
    private static final double[][] DEPARTURE = {
            {0, 0.5}, {0.1, 0.49}, {0.2, 0.46}, {0.29, 0.41}, {0.36, 0.34}, {0.42, 0.26}, {0.47, 0.17}, {0.49, 0.08},
            {0.5, -0.03}, {0.48, -0.13}, {0.45, -0.22}, {0.4, -0.31}, {0.33, -0.38}, {0.24, -0.44}, {0.15, -0.48}, {0.05, -0.5},
            {-0.05, -0.5}, {-0.15, -0.48}, {-0.24, -0.44}, {-0.33, -0.38}, {-0.4, -0.31}, {-0.45, -0.22}, {-0.48, -0.13}, {-0.5, -0.03},
            {-0.49, 0.08}, {-0.47, 0.17}, {-0.42, 0.26}, {-0.36, 0.34}, {-0.29, 0.41}, {-0.2, 0.46}, {-0.1, 0.49}, {0, 0.5}
    };
    private final ServerWorld world;
    private boolean firelord;

    WarpedTeleporter(ServerWorld world) { this.world = world; }

    void firelord(boolean active) { firelord = active; }

    int tick(Vec3d feet, int age) {
        particle(ParticleTypes.REVERSE_PORTAL, feet.add(0, 1, 0), 1, chance(1), 0.5, 0.1);
        return Math.min(age + 1, REARM_BEAT);
    }

    boolean hurt(MobEntity body, int age, List<ServerPlayerEntity> active) {
        var source = body.getPos();
        sound(SoundEvents.BLOCK_ENDER_CHEST_OPEN, source, 1.5f, 1);
        sound(SoundEvents.ENTITY_ENDER_EYE_DEATH, source, 1.5f, 0);
        particle(ParticleTypes.FALLING_OBSIDIAN_TEAR, source.add(0, 1, 0), 10, 5, 1, 0);
        if (age < REARM_BEAT || !(body.getTarget() instanceof ServerPlayerEntity target)
                || !target.isAlive() || target.isSpectator() || !active.contains(target)) return false;
        if (body.squaredDistanceTo(target) <= 9) return move(body, target.getPos());
        var destination = PortalStage.magmaPoints().stream().min(Comparator.comparingDouble(target::squaredDistanceTo)).orElseThrow();
        departure(source.add(0, 1, 0));
        for (int index = 0; index < 2; index++) sound(SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, source, 2, 0);
        if (!move(body, destination)) return false;
        for (int index = 0; index < 2; index++) sound(SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, destination, 2, 2);
        arrival(destination.add(0, 1, 0), world.getRandom().nextBetween(-180, 180), world.getRandom().nextBetween(-90, 90));
        return true;
    }

    static int cooldownAfterHit(int age) { return age >= REARM_BEAT ? 0 : age; }

    private boolean move(MobEntity body, Vec3d at) {
        var horizontalVelocity = body.getVelocity().multiply(1, 0, 1);
        if (!body.teleport(world, at.x, at.y, at.z, Set.of(), body.getYaw(), body.getPitch(), true)) return false;
        body.setVelocity(horizontalVelocity);
        body.fallDistance = 0;
        body.setOnGround(true);
        body.getNavigation().stop();
        return true;
    }

    private void departure(Vec3d point) {
        particle(ParticleTypes.EXPLOSION, point, 1, chance(1), 0, 0);
        particle(ParticleTypes.PORTAL, point, 200, 100, 0, 1);
        for (var direction : DEPARTURE) {
            PlParticles.otherLevels(world, ParticleTypes.DRAGON_BREATH, point, 0, chance(0), direction[0], 0, direction[1], 0.1);
        }
    }

    private void arrival(Vec3d point, int yaw, int pitch) {
        for (int sample = 1; sample <= 35; sample++) {
            var normal = FunctionLaserEffects.forward(sample * 10, 0);
            var facing = FunctionLaserEffects.localOffset(yaw, pitch, quantize(normal.x), 0, quantize(normal.z));
            PlParticles.otherLevels(world, ParticleTypes.DRAGON_BREATH, point, 0, -1,
                    quantize(facing.x), quantize(facing.y), quantize(facing.z), 0.1);
        }
    }

    private static double quantize(double coordinate) { return (float) (MathHelper.floor(coordinate * 10_000) * 0.0001); }

    void death(Vec3d feet) {
        for (int index = 0; index < 5; index++) sound(SoundEvents.BLOCK_ENDER_CHEST_OPEN, feet, 1.5f, 1);
        var point = feet.add(0, 1, 0);
        particle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, point, 50, 25, 1, 0);
        particle(ParticleTypes.PORTAL, point, 200, 100, 0, 1);
        particle(ParticleTypes.SOUL, point, 10, 5, 0, 0.1);
        particle(ParticleTypes.FLASH, point, 1, chance(1), 0, 0);
        particle(ParticleTypes.GUST, point, 1, chance(1), 0, 0);
    }

    private int chance(int count) { return firelord && world.getRandom().nextBoolean() ? count : -1; }
    private int fewer(int count) { return firelord ? count : -1; }

    private void particle(ParticleEffect effect, Vec3d at, int all, int reduced, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, all, fewer(reduced), spread, spread, spread, speed);
    }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.RECORDS, volume, pitch);
    }
}
