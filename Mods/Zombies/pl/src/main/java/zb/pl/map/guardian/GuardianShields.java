package zb.pl.map.guardian;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/** Neutralization shields, hit feedback and per-viewer particles for R30. */
final class GuardianShields {
    private static final DustParticleEffect RED = new DustParticleEffect(0xffff0000, 1.5f);
    private static final double[][] RING = {
            {0.0, -2.0, -0.31, -1.98, -0.6, -1.91},
            {-0.89, -1.79, -1.15, -1.64, -1.39, -1.44},
            {-1.59, -1.21, -1.76, -0.96, -1.88, -0.68},
            {-1.96, -0.38, -2.0, -0.08, -1.99, 0.23},
            {-1.93, 0.53, -1.83, 0.82, -1.68, 1.09},
            {-1.49, 1.33, -1.27, 1.54, -1.02, 1.72},
            {-0.75, 1.86, -0.46, 1.95, -0.15, 1.99},
            {0.15, 1.99, 0.46, 1.95, 0.75, 1.86},
            {1.02, 1.72, 1.27, 1.54, 1.49, 1.33},
            {1.68, 1.09, 1.83, 0.82, 1.93, 0.53},
            {1.99, 0.23, 2.0, -0.08, 1.96, -0.38},
            {1.88, -0.68, 1.76, -0.96, 1.59, -1.21},
            {1.39, -1.44, 1.15, -1.64, 0.89, -1.79},
            {0.6, -1.91, 0.31, -1.98, 0.0, -2.0},
    };
    private final ServerWorld world;
    private final GuardianPulseVisuals visuals;
    private final Map<GuardianEntity, Shield> active = new LinkedHashMap<>();
    private long lastRetaliation = Long.MIN_VALUE;

    GuardianShields(ServerWorld world, GuardianPulseVisuals visuals) {
        this.world = world;
        this.visuals = visuals;
    }

    void protect(GuardianEntity bearer, boolean warped) {
        var at = bearer.getPos();
        active.put(bearer, new Shield(at));
        visuals.particle(ParticleTypes.END_ROD, at.add(0, 1, 0), 100, 0, 0.3);
        visuals.sound(SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR, at, 10, 2);
        var notice = Text.translatable("zb.zombie.guardian.shield.tellraw." + (warped ? 1 : 0));
        for (var player : world.getPlayers()) {
            player.sendMessage(notice, false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void hurtCue(GuardianEntity bearer, boolean warped) {
        var at = bearer.getPos();
        visuals.sound(warped ? SoundEvents.ENTITY_ELDER_GUARDIAN_HURT : SoundEvents.ENTITY_GUARDIAN_HURT, at, 2, 1);
        visuals.particle(RED, at.add(0, 1, 0), 20, 1, 0);
    }

    void deflect(GuardianEntity bearer, ServerPlayerEntity shooter) {
        long time = world.getTime();
        if (time == lastRetaliation) return;
        lastRetaliation = time;
        var at = bearer.getPos();
        visuals.particle(ParticleTypes.END_ROD, at.add(0, 1, 0), 30, 0, 0.2);
        visuals.particle(ParticleTypes.FLASH, at.add(0, 1, 0), 1, 0, 0);
        visuals.sound(SoundEvents.BLOCK_ANVIL_LAND, at, 3, 2);
        shooter.damage(world, world.getDamageSources().mobAttack(bearer), 3);
    }

    void tick() {
        active.entrySet().removeIf(entry -> {
            var bearer = entry.getKey();
            if (!bearer.isAlive() || bearer.isRemoved()) return true;
            var shield = entry.getValue();
            var at = shield.position;
            // The old shield tick moved its anchor before emitting from the incoming command position.
            shield.position = bearer.getPos().add(0, 1, 0);
            var frame = shield.nextFrame();
            for (var viewer : world.getPlayers()) {
                var view = new GuardianAim(viewer.getYaw(), viewer.getPitch());
                var origin = at.add(view.offset(0, 0, -1));
                var plane = new GuardianAim(view.yaw(), view.pitch() + 90);
                for (int point = 0; point < frame.length; point += 2) {
                    var position = origin.add(plane.offset(frame[point], 0, frame[point + 1]));
                    world.spawnParticles(viewer, ParticleTypes.END_ROD, true, false, position.x, position.y, position.z, 1, 0, 0, 0, 0);
                }
            }
            return false;
        });
    }

    void clear() {
        active.clear();
        lastRetaliation = Long.MIN_VALUE;
    }

    private static final class Shield {
        private Vec3d position;
        private int frame;

        Shield(Vec3d position) { this.position = position; }

        double[] nextFrame() {
            var points = RING[frame];
            frame = (frame + 1) % RING.length;
            return points;
        }
    }
}
