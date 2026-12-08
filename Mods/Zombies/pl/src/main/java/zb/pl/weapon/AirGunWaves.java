package zb.pl.weapon;

import zb.pl.weapon.Gun;
import zb.pl.weapon.GunKnockback;
import zb.pl.weapon.GunRayAim;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.StatusEffectDuration;
import zb.pl.presentation.ParticleAudience;

/** The delayed air gun wave stays at its emission point until it applies the final push. */
final class AirGunWaves {
    private static final Frame[] FRAMES = {
            new Frame(45, 1.5, -0.0125, 0.175),
            new Frame(40, 1.25, 0, 0.1625),
            new Frame(35, 1, 0.0125, 0.15)
    };
    private final ArrayList<Wave> pending = new ArrayList<>();
    private final GunKnockback knockback;
    private final ParticleAudience particles;

    AirGunWaves(GunKnockback knockback, ParticleAudience particles) {
        this.knockback = knockback;
        this.particles = particles;
    }

    void add(ServerPlayerEntity shooter, Vec3d rayPosition, Vec3d probeDirection, Gun gun) {
        var at = rayPosition.subtract(probeDirection);
        var shooterDirection = GunRayAim.localForward(shooter.getYaw(), shooter.getPitch());
        float yaw = GunRayAim.facing(at, shooterDirection).yaw();
        pending.add(new Wave(shooter.getWorld(), at, yaw, gun.waveTicks(), gun.wavePunch(), gun.maximum() ? 8 : 5));
    }

    void tick(Set<LivingEntity> targets) { pending.removeIf(wave -> wave.tick(targets)); }
    void clear() { pending.clear(); }

    static Vec3d pushOrigin(Vec3d at, Vec3d forward, Vec3d feet) {
        if (feet.squaredDistanceTo(at) > 25) return null;
        var towardWave = GunRayAim.lookAt(feet, at).forward();
        var probe = feet.add(towardWave).add(forward);
        return probe.squaredDistanceTo(feet) <= 1.25 * 1.25 ? probe : null;
    }

    private record Frame(int halfAngle, double radius, double height, double speed) {
        void render(ParticleAudience particles, ServerWorld world, Vec3d at, float yaw, Vec3d forward) {
            var center = at.subtract(forward.multiply(radius)).add(0, height, 0);
            var velocity = forward.multiply(2);
            for (int angle = -halfAngle; angle <= halfAngle; angle += 5) {
                var point = center.add(GunRayAim.localForward(yaw + angle, 0).multiply(radius));
                particles.weapon(world, ParticleTypes.END_ROD, true, false, point.x, point.y, point.z, 0,
                        velocity.x, velocity.y, velocity.z, speed);
            }
        }
    }

    private final class Wave {
        private final ServerWorld world;
        private final Vec3d at;
        private final float yaw;
        private final Vec3d forward;
        private final int punch;
        private final int levitationTicks;
        private int remaining;

        Wave(ServerWorld world, Vec3d at, float yaw, int remaining, int punch, int levitationTicks) {
            this.world = world;
            this.at = at;
            this.yaw = yaw;
            this.forward = GunRayAim.localForward(yaw, 0);
            this.remaining = remaining;
            this.punch = punch;
            this.levitationTicks = levitationTicks;
        }

        boolean tick(Set<LivingEntity> targets) {
            if (remaining > FRAMES.length) {
                remaining--;
                return false;
            }
            FRAMES[--remaining].render(particles, world, at, yaw, forward);
            if (remaining != 0) return false;
            for (var target : targets) {
                if (!(target instanceof MobEntity mob) || !mob.isAlive() || mob.getWorld() != world) continue;
                var pushOrigin = pushOrigin(at, forward, mob.getPos());
                if (pushOrigin == null) continue;
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 20, 0, false, false));
                var levitation = mob.getStatusEffect(StatusEffects.LEVITATION);
                if (levitation != null) ((StatusEffectDuration) levitation).zb$setDuration(levitationTicks);
                knockback.strike(mob, pushOrigin, at, punch);
            }
            return true;
        }
    }
}
