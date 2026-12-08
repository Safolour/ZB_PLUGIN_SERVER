package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** Entrance, ordinary travel and shield return share the authored spiral and follow flames. */
final class FirelordTravel {
    enum Kind { INTRO, NORMAL, SHIELD_RETURN }
    private static final SoundEvent ARRIVAL = SoundEvent.of(Identifier.ofVanilla("entity.blaze.teleport"));
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final List<Trail> trails = new ArrayList<>();
    private Flight flight;

    FirelordTravel(ServerWorld world, FirelordVisuals visuals) {
        this.world = world;
        this.visuals = visuals;
    }

    boolean moving() { return flight != null; }
    boolean arrived() { return flight != null && flight.arrived; }
    Vec3d destination() { return flight.destination; }

    void start(Vec3d from, Vec3d to, Kind kind, Vec3d heading) {
        flight = new Flight(from, to, kind == Kind.NORMAL ? heading : Vec3d.ZERO);
        switch (kind) {
            case INTRO -> {
                PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, from, 1, -1, 0);
                PlParticles.otherLevels(world, ParticleTypes.FLASH, from, 1, -1, 0);
            }
            case NORMAL -> {
                PlParticles.otherLevels(world, ParticleTypes.FLASH, from, 1, visuals.fewerChance(1), 0);
                departureBurst(from);
            }
            case SHIELD_RETURN -> departureBurst(from);
        }
    }

    private void departureBurst(Vec3d from) {
        PlParticles.otherLevels(world, ParticleTypes.FLAME, from, 20, 10, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, from, 20, 10, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, from, 1, visuals.fewerChance(1), 0);
    }

    void tick(ZombieEntity body) {
        if (flight != null) flight.tick();
        var center = flight == null ? null : flight.position;
        trails.removeIf(trail -> trail.tick(body, center));
    }

    Vec3d finish(boolean valid) {
        Vec3d destination = flight.destination;
        if (valid) {
            var at = flight.position;
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, visuals.fewerChance(1), 0);
            PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, visuals.fewerChance(1), 0);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at, 15, 7, 0.3, 0.3, 0.3, 0.08);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at, -1, visuals.fewerChance(1), 0.3, 0.3, 0.3, 0.08);
            visuals.sound(ARRIVAL, SoundCategory.HOSTILE, at, 2, 1);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, destination, 15, 7, 0.3, 0.3, 0.3, 0.1);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, destination, -1, visuals.fewerChance(1), 0.3, 0.3, 0.3, 0.1);
            flight.flames.forEach(flame -> trails.add(new Trail(flame)));
        } else flight.flames.forEach(visuals::remove);
        flight = null;
        return destination.subtract(0, 1, 0);
    }

    void clear() {
        if (flight != null) flight.flames.forEach(visuals::remove);
        flight = null;
        trails.forEach(trail -> visuals.remove(trail.flame));
        trails.clear();
    }

    private final class Flight {
        private final Vec3d destination;
        private final Vec3d heading;
        private final List<BlockDisplayEntity> flames = new ArrayList<>(3);
        private Vec3d position;
        private int age;
        private boolean arrived;

        private Flight(Vec3d from, Vec3d destination, Vec3d heading) {
            this.position = from;
            this.destination = destination;
            this.heading = heading;
        }

        private void tick() {
            ++age;
            floatSpread();
            var axes = Axes.face(destination.subtract(position));
            if (flames.isEmpty()) {
                for (int index = 0; index < 3; index++) flames.add(visuals.flame(position, false));
            }
            for (int index = 0; index < flames.size(); index++) {
                var display = flames.get(index);
                if (age <= FirelordVisuals.CLIPS.travel().length) {
                    double[] pose = FirelordVisuals.CLIPS.travel()[age - 1][index];
                    display.setPosition(position.add(axes.offset(pose)).add(heading.multiply(pose[3])));
                }
                var at = display.getPos();
                PlParticles.otherLevels(world, ParticleTypes.SMALL_FLAME, at, 2, 1, 0.05, 0.05, 0.05, 0.01);
                PlParticles.otherLevels(world, ParticleTypes.SMOKE, at, 1, visuals.fewerChance(1), 0.03, 0.03, 0.03, 0.01);
            }
            // The arrival gate is evaluated at the emitter before this beat's movement.
            arrived = position.squaredDistanceTo(destination) <= 0.7 * 0.7 || age >= 100;
            if (!arrived) position = position.add(axes.forward.multiply(0.4));
        }

        private void floatSpread() {
            PlParticles.otherLevels(world, ParticleTypes.FLAME, position, 3, 1, 0.04, 0.04, 0.04, 0.03);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, position, -1, visuals.fewerChance(1), 0.04, 0.04, 0.04, 0.03);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, position, 1, visuals.fewerChance(1), 0.01);
            PlParticles.otherLevels(world, ParticleTypes.DRIPPING_LAVA, position, 2, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    private final class Trail {
        private final BlockDisplayEntity flame;

        private Trail(BlockDisplayEntity flame) { this.flame = flame; }

        private boolean tick(ZombieEntity body, Vec3d movingTarget) {
            var at = flame.getPos();
            boolean stationary = movingTarget == null;
            if (stationary && (body == null || !body.isAlive() || at.subtract(0, 1, 0).squaredDistanceTo(body.getPos()) <= 1.4 * 1.4)) {
                visuals.remove(flame);
                return true;
            }
            PlParticles.otherLevels(world, ParticleTypes.SMALL_FLAME, at, 1, visuals.fewerChance(1), 0);
            PlParticles.otherLevels(world, ParticleTypes.SMOKE, at, 1, visuals.fewerChance(1), 0);
            var target = stationary ? body.getEyePos() : movingTarget;
            flame.setPosition(at.add(FirelordProjectiles.fireDirection(at, target, 0, false).multiply(0.4)));
            return false;
        }
    }

    /** Coordinates in the same local frame as the original flight offsets. */
    private record Axes(Vec3d forward, Vec3d up, Vec3d left) {
        static Axes face(Vec3d delta) {
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            var forward = FirelordProjectiles.direction(yaw, pitch);
            var up = FirelordProjectiles.direction(yaw, pitch - 90);
            return new Axes(forward, up, forward.crossProduct(up).multiply(-1));
        }

        Vec3d offset(double[] pose) {
            return forward.multiply(pose[2]).add(up.multiply(pose[1])).add(left.multiply(pose[0]));
        }
    }
}
