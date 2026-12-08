package zb.pl.settings;

import java.util.List;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.pl.PortalLabRuntime;

import zb.pl.presentation.ParticleAudience;

/** Wires Portal Lab's viewer preferences into the shared particle emitter. */
public final class PlParticles {
    public static final ParticleAudience AUDIENCE = new ParticleAudience((viewer, weapon) -> switch (PortalLabRuntime.particleDetail(viewer, weapon)) {
        case ALL -> ParticleAudience.Detail.ALL;
        case FEWER -> ParticleAudience.Detail.FEWER;
        case OFF -> ParticleAudience.Detail.OFF;
    });

    private PlParticles() {}

    public static void other(ServerWorld world, ParticleEffect effect, boolean forced, boolean important,
                             double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        AUDIENCE.other(world, effect, forced, important, x, y, z, count, dx, dy, dz, speed);
    }

    public static void mapCue(ServerWorld world, ParticleEffect effect, Vec3d at, int count, double x, double y, double z, double speed) {
        AUDIENCE.mapCue(world, effect, at, count, x, y, z, speed);
    }

    public static void otherLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer, double speed) {
        AUDIENCE.otherLevels(world, effect, at, all, fewer, speed);
    }

    public static void otherLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer,
                                   double dx, double dy, double dz, double speed) {
        AUDIENCE.otherLevels(world, effect, at, all, fewer, dx, dy, dz, speed);
    }

    public static void otherNormalLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer, double speed) {
        AUDIENCE.otherNormalLevels(world, effect, at, all, fewer, speed);
    }

    public static void otherNormalLevels(ServerWorld world, ParticleEffect effect, Vec3d at, int all, int fewer,
                                         double dx, double dy, double dz, double speed) {
        AUDIENCE.otherNormalLevels(world, effect, at, all, fewer, dx, dy, dz, speed);
    }

    public static void otherLevelsWithin(ServerWorld world, ParticleEffect effect, Vec3d at, double radius,
                                         int all, int fewer, double dx, double dy, double dz, double speed) {
        AUDIENCE.otherLevelsWithin(world, effect, at, radius, all, fewer, dx, dy, dz, speed);
    }

    public static void otherLevelsWithin(ServerWorld world, ParticleEffect effect, Vec3d selector, Vec3d at, double radius,
                                         int all, int fewer, double dx, double dy, double dz, double speed) {
        AUDIENCE.otherLevelsWithin(world, effect, selector, at, radius, all, fewer, dx, dy, dz, speed);
    }

    public static void otherDirections(ServerWorld world, ParticleEffect effect, Vec3d at, double radius,
                                       List<Vec3d> directions, double speed) {
        AUDIENCE.otherDirections(world, effect, at, radius, directions, speed);
    }

    public static void otherFullWithin(ServerWorld world, ParticleEffect effect, boolean forced, Vec3d viewerCenter,
                                       double radius, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        AUDIENCE.otherFullWithin(world, effect, forced, viewerCenter, radius, at, count, dx, dy, dz, speed);
    }

    public static void weapon(ServerWorld world, ParticleEffect effect, boolean forced, boolean important,
                               double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        AUDIENCE.weapon(world, effect, forced, important, x, y, z, count, dx, dy, dz, speed);
    }

    public static void weaponFixed(ServerWorld world, ParticleEffect effect, boolean forced, boolean reduced,
                                   Vec3d at, int count, double spread, double speed) {
        AUDIENCE.weaponFixed(world, effect, forced, reduced, at, count, spread, speed);
    }

    public static void weaponTrail(ServerWorld world, ParticleEffect effect, double x, double y, double z, int count,
                                   double dx, double dy, double dz, double speed, boolean close) {
        AUDIENCE.weaponTrail(world, effect, x, y, z, count, dx, dy, dz, speed, close);
    }
}
