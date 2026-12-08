package zb.pl.presentation;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.server.network.ServerPlayerEntity;

/** Per-viewer distribution for authored effects. Collision and hit tests remain in the emitter. */
public final class ParticleAudience {
    public enum Detail { ALL, FEWER, OFF }

    private final BiFunction<ServerPlayerEntity, Boolean, Detail> detail;

    /** The map may resolve effect and weapon preferences independently for each viewer. */
    public ParticleAudience(BiFunction<ServerPlayerEntity, Boolean, Detail> detail) {
        this.detail = Objects.requireNonNull(detail);
    }

    public void other(ServerWorld world, ParticleEffect effect, boolean forced, boolean important,
                             double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        send(world, effect, false, forced, important, x, y, z, count, dx, dy, dz, speed, true);
    }

    /** Map cues authored without the particle selector (still subject to vanilla distance). */
    public void mapCue(ServerWorld world, ParticleEffect effect, Vec3d at, int count, double x, double y, double z, double speed) {
        world.spawnParticles(effect, true, false, at.x, at.y, at.z, count, x, y, z, speed);
    }

    /** Authored count for each visible level. A negative count skips that level. */
    public void otherLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer, double speed) {
        otherLevels(world, effect, at, all, fewer, 0, 0, 0, speed);
    }

    public void otherLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer,
                                   double dx, double dy, double dz, double speed) {
        otherLevelsWithin(world, effect, at, Double.POSITIVE_INFINITY, all, fewer, dx, dy, dz, speed);
    }

    public void otherNormalLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer, double speed) {
        otherNormalLevels(world, effect, at, all, fewer, 0, 0, 0, speed);
    }

    public void otherNormalLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer,
                                  double dx, double dy, double dz, double speed) {
        otherLevelsWithin(world, effect, at, at, Double.POSITIVE_INFINITY, all, fewer, dx, dy, dz, speed, false);
    }

    /** An authored selector radius around the particle's position, with independent counts per level. */
    public void otherLevelsWithin(ServerWorld world, ParticleEffect effect, Vec3d at, double radius,
                                         int all, int fewer, double dx, double dy, double dz, double speed) {
        otherLevelsWithin(world, effect, at, at, radius, all, fewer, dx, dy, dz, speed);
    }

    public void otherLevelsWithin(ServerWorld world, ParticleEffect effect, Vec3d selector, Vec3d at, double radius,
                                         int all, int fewer, double dx, double dy, double dz, double speed) {
        otherLevelsWithin(world, effect, selector, at, radius, all, fewer, dx, dy, dz, speed, true);
    }

    private void otherLevelsWithin(ServerWorld world, ParticleEffect effect, Vec3d selector, Vec3d at, double radius,
                                          int all, int fewer, double dx, double dy, double dz, double speed, boolean forced) {
        double squared = radius * radius;
        for (var viewer : world.getPlayers()) {
            if (viewer.squaredDistanceTo(selector) > squared) continue;
            int count = switch (detail.apply(viewer, false)) {
                case ALL -> all;
                case FEWER -> fewer;
                case OFF -> -1;
            };
            if (count >= 0) world.spawnParticles(viewer, effect, forced, false, at.x, at.y, at.z, count, dx, dy, dz, speed);
        }
    }

    /** Count zero encodes a directional particle. Use every direction at both visible levels. */
    public void otherDirections(ServerWorld world, ParticleEffect effect, Vec3d at, double radius,
                                       List<Vec3d> directions, double speed) {
        double radiusSquared = radius * radius;
        for (var viewer : world.getPlayers()) {
            if (viewer.squaredDistanceTo(at) > radiusSquared || detail.apply(viewer, false) == Detail.OFF) continue;
            for (Vec3d direction : directions) {
                world.spawnParticles(viewer, effect, true, false, at.x, at.y, at.z, 0,
                        direction.x, direction.y, direction.z, speed);
            }
        }
    }

    /** Full-detail effects with an authored selector range, independent of the packet's vanilla range. */
    public void otherFullWithin(ServerWorld world, ParticleEffect effect, boolean forced, Vec3d viewerCenter,
                                       double radius, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        double squared = radius * radius;
        for (var viewer : world.getPlayers()) {
            if (viewer.squaredDistanceTo(viewerCenter) <= squared && detail.apply(viewer, false) == Detail.ALL) {
                world.spawnParticles(viewer, effect, forced, false, at.x, at.y, at.z, count, dx, dy, dz, speed);
            }
        }
    }

    public void weapon(ServerWorld world, ParticleEffect effect, boolean forced, boolean important,
                               double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        send(world, effect, true, forced, important, x, y, z, count, dx, dy, dz, speed, true);
    }

    /** Used for authored particles which retain their exact count at both visible levels, or only at the full level. */
    public void weaponFixed(ServerWorld world, ParticleEffect effect, boolean forced, boolean reduced,
                                   Vec3d at, int count, double spread, double speed) {
        for (var viewer : world.getPlayers()) {
            var viewerDetail = detail.apply(viewer, true);
            if (viewerDetail == Detail.ALL || reduced && viewerDetail == Detail.FEWER) {
                world.spawnParticles(viewer, effect, forced, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
            }
        }
    }

    public void weaponTrail(ServerWorld world, ParticleEffect effect, double x, double y, double z, int count,
                                   double dx, double dy, double dz, double speed, boolean close) {
        send(world, effect, true, true, false, x, y, z, count, dx, dy, dz, speed, close);
    }

    private void send(ServerWorld world, ParticleEffect effect, boolean weapon, boolean forced, boolean important,
                             double x, double y, double z, int count, double dx, double dy, double dz, double speed, boolean reducedVisible) {
        for (var viewer : world.getPlayers()) {
            var setting = detail.apply(viewer, weapon);
            if (setting == Detail.OFF) continue;
            int amount = count;
            if (setting == Detail.FEWER) {
                if (!reducedVisible) continue;
                if (weapon || count <= 1) {
                    if (effect != ParticleTypes.SONIC_BOOM && ThreadLocalRandom.current().nextBoolean()) continue;
                } else {
                    amount = Math.max(1, (count + 1) / 2);
                }
            }
            world.spawnParticles(viewer, effect, forced, important, x, y, z, amount, dx, dy, dz, speed);
        }
    }
}
