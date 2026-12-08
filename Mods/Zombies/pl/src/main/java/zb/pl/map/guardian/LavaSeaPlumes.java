package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** R30's ambient eruptions, independent of physical lava, guardians and their attacks. */
final class LavaSeaPlumes {
    static final int LIFETIME = 45;
    private static final int[] SEA_LEVELS = {91, 87, 83, 87, 91};
    private final ServerWorld world;
    private final Supplier<BlockPos> site;
    private final Cadence cadence = new Cadence();
    private final List<Plume> plumes = new ArrayList<>();

    LavaSeaPlumes(ServerWorld world, Supplier<BlockPos> site) {
        this.world = world;
        this.site = site;
    }

    void tick(int phase) {
        if (cadence.tick(phase >= 0)) {
            var position = markerPosition(site.get(), phase);
            var random = world.getRandom();
            plumes.add(new Plume(position,
                    random.nextBetween(-180, 180), random.nextBetween(2, 4)));
        }
        plumes.removeIf(Plume::tick);
    }

    void clear() {
        cadence.reset();
        plumes.clear();
    }

    static Vec3d markerPosition(BlockPos site, int phase) {
        return Vec3d.ofBottomCenter(site.withY(SEA_LEVELS[phase] + 1));
    }

    static Vec3d point(Vec3d origin, float yaw, int radius, int age) {
        // Particles use the marker's incoming rotation, before that tick's four-degree tip.
        return origin.add(Vec3d.fromPolar(-4.0f * (age - 1), yaw).multiply(radius));
    }

    static final class Cadence {
        private int elapsed;

        boolean tick(boolean inFight) {
            if (!inFight || ++elapsed <= 20) return false;
            elapsed = 0;
            return true;
        }

        void reset() { elapsed = 0; }
    }

    private final class Plume {
        private final Vec3d origin;
        private final int yaw;
        private final int radius;
        private int age;

        Plume(Vec3d origin, int yaw, int radius) {
            this.origin = origin;
            this.yaw = yaw;
            this.radius = radius;
        }

        boolean tick() {
            Vec3d at = point(origin, yaw, radius, ++age);
            if (age == 1) emit(ParticleTypes.LARGE_SMOKE, at, radius + 1, 0, 0.1);
            emit(ParticleTypes.TRIAL_SPAWNER_DETECTION, at, 1, 0, 0);
            emit(ParticleTypes.FLAME, at, 1, 0.02, 0.02);
            if (age == LIFETIME) emit(ParticleTypes.LAVA, at, radius + 1, 0, 0);
            return age == LIFETIME;
        }

        private void emit(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
            PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
        }
    }
}
