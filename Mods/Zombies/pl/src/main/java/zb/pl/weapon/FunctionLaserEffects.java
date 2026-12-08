package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ParticleAudience;

/** The authored spiral, flash and beam particles for the shared laser visual. */
public final class FunctionLaserEffects {
    private static final double[][][] CHARGE = load();
    private static final DustColorTransitionParticleEffect SPIRAL =
            new DustColorTransitionParticleEffect(0xff0099ff, 0xffff0000, 0.875f);
    private static final DustColorTransitionParticleEffect BEAM =
            new DustColorTransitionParticleEffect(0xff000000, 0xffff0000, 4);

    private FunctionLaserEffects() {}

    public static void windup(ParticleAudience particles, ServerWorld world, Vec3d center, float yaw, float pitch, int tick) {
        var forward = GunRayAim.localForward(yaw, pitch);
        var up = GunRayAim.localForward(yaw, pitch - 90);
        var left = forward.crossProduct(up).negate();
        for (var offset : CHARGE[tick - 1]) {
            var at = center.add(left.multiply(offset[0])).add(up.multiply(offset[1])).add(forward.multiply(offset[2]));
            particles.otherLevels(world, SPIRAL, at, 1, 1, 0);
        }
    }

    public static Vec3d forward(float yaw, float pitch) { return GunRayAim.localForward(yaw, pitch); }

    public static Vec3d face(Vec3d from, Vec3d point) { return GunRayAim.lookAt(from, point).forward(); }

    public static Vec3d localOffset(float yaw, float pitch, double height, double distance) {
        return forward(yaw, pitch).multiply(distance).add(forward(yaw, pitch - 90).multiply(height));
    }

    public static Vec3d localOffset(float yaw, float pitch, double side, double height, double distance) {
        var forward = forward(yaw, pitch);
        var up = forward(yaw, pitch - 90);
        var lateral = forward.crossProduct(up).negate();
        return forward.multiply(distance).add(up.multiply(height)).add(lateral.multiply(side));
    }

    public static Vec3d localOffset(Vec3d from, Vec3d toward, double height, double distance) {
        var aim = GunRayAim.lookAt(from, toward);
        return localOffset(aim.yaw(), aim.pitch(), height, distance);
    }

    public static void flash(ParticleAudience particles, ServerWorld world, Vec3d eyes) { flash(particles, world, eyes, Double.POSITIVE_INFINITY); }

    public static void flash(ParticleAudience particles, ServerWorld world, Vec3d at, double radius) {
        particles.otherLevelsWithin(world, ParticleTypes.EXPLOSION, at, radius, 1, 1, 0, 0, 0, 0);
        particles.otherLevelsWithin(world, ParticleTypes.FLASH, at, radius, 1, 1, 0, 0, 0, 0);
    }

    public static void ray(ParticleAudience particles, ServerWorld world, Vec3d at) { ray(particles, world, at, Double.POSITIVE_INFINITY); }

    public static void ray(ParticleAudience particles, ServerWorld world, Vec3d at, double radius) {
        particles.otherLevelsWithin(world, BEAM, at, radius, 5, 5, 0.3, 0.3, 0.3, 0);
    }

    private static double[][][] load() {
        var in = Objects.requireNonNull(FunctionLaserEffects.class.getResourceAsStream("/zb_pl/function_laser_charge.json"));
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, double[][][].class);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Invalid Function laser charge frames", failure);
        }
    }
}
