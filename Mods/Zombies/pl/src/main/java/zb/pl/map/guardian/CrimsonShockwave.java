package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** The crimson guardian's three expanding rings, including their independent sampling clocks. */
final class CrimsonShockwave {
    private static final Identifier MODEL = Identifier.of("custom", "crimson_circle");
    private static final int LIFETIME = 200;
    private final ServerWorld world;
    private final GuardianPulseVisuals visuals;
    private final Consumer<Entity> remove;
    private final List<Ring> rings = new ArrayList<>();

    CrimsonShockwave(ServerWorld world, GuardianPulseVisuals visuals, Consumer<Entity> remove) {
        this.world = world;
        this.visuals = visuals;
        this.remove = remove;
    }

    void start(GuardianEntity guardian) {
        visuals.warn(guardian, "zombie.crimsonguardian", Formatting.DARK_RED, "zb.zombie.guardian.shockwave.");
    }

    void cast(GuardianEntity guardian, int tick) {
        if (tick != 40 && tick != 65 && tick != 90) return;
        guardian.setGlowing(false);
        var at = guardian.getPos();
        visuals.burst(at, ParticleTypes.FLAME);
        rings.add(new Ring(at, guardian, visuals.ring(at, MODEL)));
    }

    void tick(List<ServerPlayerEntity> active) {
        rings.removeIf(ring -> {
            if (!ring.tick(active)) return false;
            remove.accept(ring.display);
            return true;
        });
    }

    void clear() {
        rings.forEach(ring -> remove.accept(ring.display));
        rings.clear();
    }

    static GuardianRingBand shell(int age) {
        return new GuardianRingBand(Math.max(0, age - 24) * 0.5, Math.max(0, age - 10) * 0.5);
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
            GuardianPulseVisuals.scale(display, ++age * 0.5f);
            if (age % 10 == 0 && !guardian.isRemoved() && guardian.isAlive()) {
                var target = shell(age).firstAtHeight(origin, active);
                if (target != null) target.damage(world, world.getDamageSources().mobAttack(guardian), 6);
            }
            return age == LIFETIME || display.isRemoved();
        }
    }
}
