package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.PlayerMotion;

/** The warped guardian's contracting rings and delayed pull. */
final class WarpedAttract {
    private static final Identifier MODEL = Identifier.of("custom", "warped_circle");
    private static final int LIFETIME = 80, FIRST_VISIBLE = 9;
    private final GuardianPulseVisuals visuals;
    private final Consumer<Entity> remove;
    private final List<Ring> rings = new ArrayList<>();
    private final Map<ServerPlayerEntity, Vec3d> pending = new HashMap<>();

    WarpedAttract(GuardianPulseVisuals visuals, Consumer<Entity> remove) {
        this.visuals = visuals;
        this.remove = remove;
    }

    void start(GuardianEntity guardian) {
        visuals.warn(guardian, "zombie.warpedguardian", Formatting.DARK_AQUA, "zb.zombie.guardian.attract.");
    }

    void cast(GuardianEntity guardian, int tick) {
        if (tick > 100) return;
        var at = guardian.getPos();
        var above = at.add(0, 1, 0);
        visuals.particle(ParticleTypes.OMINOUS_SPAWNING, above, 5, 0, 3);
        if (tick != 40 && tick != 65 && tick != 90) return;
        guardian.setGlowing(false);
        visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, at, 10, 0.8f);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, at, 10, 0);
        visuals.particle(ParticleTypes.TRIAL_SPAWNER_DETECTION_OMINOUS, above, 20, 2, 0);
        visuals.particle(ParticleTypes.OMINOUS_SPAWNING, above, 20, 0, 0.5);
        rings.add(new Ring(at, guardian, visuals.ring(at, MODEL)));
    }

    void tick(List<ServerPlayerEntity> active) {
        if (!pending.isEmpty()) {
            for (var player : active) {
                Vec3d impulse = pending.get(player);
                if (impulse != null && !player.hasVehicle()) PlayerMotion.addImpulse(player, impulse);
            }
            pending.clear();
        }
        rings.removeIf(ring -> {
            if (!ring.tick(active)) return false;
            remove.accept(ring.display);
            return true;
        });
    }

    void clear() {
        rings.forEach(ring -> remove.accept(ring.display));
        rings.clear();
        pending.clear();
    }

    static GuardianRingBand shell(int age) {
        int inner = 160 - age * 2;
        return new GuardianRingBand(inner, age >= FIRST_VISIBLE ? inner + 16 : 2);
    }

    static Vec3d impulse(Vec3d from, Vec3d guardian) {
        var direction = guardian.subtract(from);
        // The old sample first faced the guardian, then took ten steps in local coordinates.
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(direction.z, direction.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(direction.y, direction.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        float bearing = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(-pitch * MathHelper.RADIANS_PER_DEGREE);
        double targetX = from.x + 10.0 * (MathHelper.cos(bearing) * horizontal);
        double targetZ = from.z + 10.0 * (MathHelper.sin(bearing) * horizontal);
        int x = MathHelper.floor(targetX * 800) - MathHelper.floor(from.x * 800);
        int z = MathHelper.floor(targetZ * 800) - MathHelper.floor(from.z * 800);
        return new Vec3d(x / 10_000.0, 0.02, z / 10_000.0);
    }

    private final class Ring {
        private final Vec3d origin;
        private final GuardianEntity guardian;
        private final ItemDisplayEntity display;
        private int age;

        Ring(Vec3d origin, GuardianEntity guardian, ItemDisplayEntity display) {
            this.origin = origin;
            this.guardian = guardian;
            this.display = display;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (++age < FIRST_VISIBLE) return display.isRemoved();
            var band = shell(age);
            GuardianPulseVisuals.scale(display, (float) band.inner());
            if (age % 5 == 0 && !guardian.isRemoved() && guardian.isAlive()) {
                var player = band.firstAtHeight(origin, active);
                if (player != null && !player.hasVehicle()) {
                    pending.merge(player, impulse(player.getPos(), guardian.getPos()), Vec3d::add);
                }
            }
            if (age == LIFETIME) visuals.burst(origin, ParticleTypes.SOUL_FIRE_FLAME);
            return age == LIFETIME || display.isRemoved();
        }
    }
}
