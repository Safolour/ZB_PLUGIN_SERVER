package zb.pl.mob;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.PortalLabRuntime;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Rampart holds a stationary weapon barrier and renders its original viewer-relative rings. */
final class RampartShields {
    private static final int RING_FRAMES = 79;
    private static final double RADIUS = 5;
    private static final int[] RING_OFFSETS = {150, 90, 30};
    private final ServerWorld world;
    private final GunModule guns;
    private final IntSupplier gunPercent;
    private final Map<MobEntity, Shield> wielders = new HashMap<>();
    private final Set<Shield> active = new LinkedHashSet<>();
    private final Map<UUID, Integer> viewerFrames = new HashMap<>();

    RampartShields(ServerWorld world, GunModule guns, IntSupplier gunPercent) {
        this.world = world;
        this.guns = guns;
        this.gunPercent = gunPercent;
    }

    void tick(MobEntity body) {
        var shield = wielders.computeIfAbsent(body, Shield::new);
        if (shield.center != null) {
            if (shield.hitCooldown > 0) --shield.hitCooldown;
            shield.clock += 20;
            if (shield.clock <= 12_000) {
                ++shield.clock;
                return;
            }
            shield.release();
        }
        ++shield.clock;
        if (shield.clock <= 380 && world.getRandom().nextInt(6) == 0) {
            shield.clock += 4;
            if (shield.clock <= 380) shield.clock += 10;
        }
        if (shield.clock <= 500) return;
        if (active.stream().anyMatch(other -> body.squaredDistanceTo(other.center) <= 49)) {
            shield.clock -= 200;
            return;
        }
        shield.raise();
    }

    void draw() {
        for (var shield : active) {
            if (shield.startedAt != world.getTime()) shield.draw();
        }
    }

    boolean shielded(MobEntity body) {
        var shield = wielders.get(body);
        return shield != null && shield.center != null;
    }

    void remove(MobEntity body) {
        var shield = wielders.remove(body);
        if (shield != null && active.remove(shield)) guns.untrackBarrier(body);
    }

    void clear() {
        active.forEach(shield -> guns.untrackBarrier(shield.body));
        active.clear();
        wielders.clear();
        viewerFrames.clear();
    }

    void debugReleaseAll() {
        for (var shield : java.util.List.copyOf(active)) shield.release();
    }

    static Vec3d ringPoint(int step) {
        double angle = step * Math.PI / 39;
        return new Vec3d(Math.round(-RADIUS * Math.sin(angle) * 100) / 100.0, 0,
                Math.round(-RADIUS * Math.cos(angle) * 100) / 100.0);
    }

    private static Vec3d spinPoint(Vec3d center, float yaw, float pitch, Vec3d offset) {
        var forward = FunctionLaserEffects.forward(yaw, pitch);
        var up = FunctionLaserEffects.forward(yaw, pitch - 90);
        var side = forward.crossProduct(up).negate();
        return center.add(forward.multiply(offset.z).add(up.multiply(offset.y)).add(side.multiply(offset.x)));
    }

    private void full(ParticleEffect particle, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, particle, at, count, -1, speed);
    }

    private void sound(SoundEvent cue, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, cue, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Shield {
        private final MobEntity body;
        private Vec3d center;
        private int clock, hitCooldown;
        private long startedAt;
        private float yaw;

        Shield(MobEntity body) { this.body = body; }

        void raise() {
            center = body.getPos();
            clock = 10_000;
            yaw = 0;
            hitCooldown = 0;
            startedAt = world.getTime();
            active.add(this);
            body.setAiDisabled(true);
            body.setVelocity(Vec3d.ZERO);
            body.setInvulnerable(true);
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 255, false, false));
            setResistance(100);
            guns.trackBarrier(body, () -> center, RADIUS, this::onStrike);
            for (int cue = 0; cue < 2; cue++) sound(SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR, center, 2, 1.5f);
            var above = center.add(0, 1, 0);
            full(ParticleTypes.FLASH, above, 1, 0);
            full(ParticleTypes.EXPLOSION, above, 1, 0);
            full(ParticleTypes.FIREWORK, above, 20, 0.2);
            sound(SoundEvents.BLOCK_BEACON_ACTIVATE, center, 2, 1);
        }

        void release() {
            guns.untrackBarrier(body);
            active.remove(this);
            center = null;
            clock = 0;
            body.setAiDisabled(false);
            body.setInvulnerable(false);
            body.removeStatusEffect(StatusEffects.SLOWNESS);
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0));
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1));
            setResistance(0);
            var at = body.getPos();
            sound(SoundEvents.BLOCK_GLASS_BREAK, at, 2, 0);
            sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, at, 2, 1);
            full(ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 20, 0.1);
            full(ParticleTypes.GUST, at.add(0, 1, 0), 1, 0);
        }

        void draw() {
            full(ParticleTypes.FIREWORK, center.add(0, 1, 0), 2, 0.25);
            full(ParticleTypes.END_ROD, spinPoint(center, yaw, 0, new Vec3d(0, 0.1, RADIUS)), 1, 0);
            PlParticles.mapCue(world, ParticleTypes.END_ROD, spinPoint(center, yaw, 0, new Vec3d(0, 0.1, -RADIUS)), 1, 0, 0, 0, 0);
            yaw += 5;
            for (var viewer : world.getPlayers()) {
                int frame = viewerFrames.merge(viewer.getUuid(), 1, (prior, one) -> (prior + one) % RING_FRAMES);
                if (PortalLabRuntime.particleDetail(viewer, false) != PlPreferences.Detail.ALL) continue;
                var first = ringPoint(frame);
                for (int degrees : RING_OFFSETS) {
                    float viewerYaw = viewer.getYaw() + degrees;
                    float viewerPitch = viewer.getPitch() - degrees;
                    glow(viewer, spinPoint(center, viewerYaw, viewerPitch, first));
                    if (frame != 39) {
                        var second = ringPoint(frame < 39 ? frame + 40 : frame - 40);
                        glow(viewer, spinPoint(center, viewerYaw, viewerPitch, second));
                    }
                }
            }
        }

        private void glow(ServerPlayerEntity viewer, Vec3d at) {
            world.spawnParticles(viewer, ParticleTypes.GLOW, true, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }

        private void onStrike(CombatStrike strike, Vec3d at) {
            if (!body.isAlive()) return;
            clock += strike.damageTenths() * gunPercent.getAsInt() / 100;
            if (hitCooldown != 0) return;
            hitCooldown = 4;
            full(ParticleTypes.SONIC_BOOM, at, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 1, 1, 0);
            sound(SoundEvents.BLOCK_GLASS_BREAK, at, 2, 2);
        }

        private void setResistance(int percent) {
            body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(percent / 100.0);
            guns.gunResistance(body, percent);
        }
    }
}
