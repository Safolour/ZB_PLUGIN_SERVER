package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Independent aftereffects continue to advance after the match awards victory. */
final class OriginDeathRays {
    private static final DustColorTransitionParticleEffect RED = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 3);
    private static final DustColorTransitionParticleEffect DARK_RED = new DustColorTransitionParticleEffect(0xff920000, 0xff000000, 3);
    private final ServerWorld world;
    private final OriginEffects effects;
    private final List<Ray> rays = new ArrayList<>();

    OriginDeathRays(ServerWorld world, OriginEffects effects) {
        this.world = world;
        this.effects = effects;
    }

    void origin(Vec3d at) {
        particle(ParticleTypes.EXPLOSION, at, 5, 0, 3);
        effects.light(at, 10, false);
        start(at, false);
    }

    void eclipse(Vec3d at) {
        particle(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        particle(ParticleTypes.EXPLOSION, at, 10, 0, 10);
        for (var block : List.of(Blocks.RED_CONCRETE, Blocks.BLACK_CONCRETE)) {
            particle(new BlockStateParticleEffect(ParticleTypes.BLOCK_MARKER, block.getDefaultState()), at, 100, 10, 0);
        }
        start(at, true);
    }

    private void start(Vec3d at, boolean eclipse) {
        for (int[] angles : OriginGeometry.rays(eclipse)) rays.add(new Ray(at, angles[0], angles[1], eclipse));
    }

    void tick() { rays.removeIf(Ray::advance); }
    void clear() { rays.clear(); }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private final class Ray {
        Vec3d at;
        float yaw, pitch;
        int age;
        final boolean eclipse;
        final long bornTick;

        Ray(Vec3d at, float yaw, float pitch, boolean eclipse) {
            this.at = at;
            this.yaw = yaw;
            this.pitch = pitch;
            this.eclipse = eclipse;
            bornTick = world.getTime();
        }

        boolean advance() {
            if (bornTick == world.getTime()) return false;
            var direction = FunctionLaserEffects.forward(yaw, pitch);
            particle(RED, at, 1, 0, 0);
            particle(eclipse ? DARK_RED : RED, at.add(direction.multiply(0.25)), 1, 0, 0);
            particle(ParticleTypes.SQUID_INK, at, 1, 0, 100_000);
            if (age == 100 || !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) {
                if (eclipse) {
                    particle(ParticleTypes.SQUID_INK, at, 3, 0, 0.2);
                    particle(ParticleTypes.SCULK_SOUL, at, 3, 0, 0.2);
                    effects.sound(SoundEvents.BLOCK_CREAKING_HEART_BREAK, at, 1.5f, 1);
                } else {
                    particle(ParticleTypes.EXPLOSION, at, 1, 0, 0);
                }
                effects.sound(SoundEvents.ENTITY_ENDER_EYE_DEATH, at, 1.5f, 1);
                return true;
            }
            at = at.add(direction.multiply(eclipse ? 0.6 : 0.7));
            yaw += 6;
            pitch = Math.clamp(pitch + (eclipse ? 3 : -1), -90, 90);
            ++age;
            return false;
        }
    }
}
