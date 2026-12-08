package zb.pl.map.firelord;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** Shared audiovisual cues for the two R40 elites and their linked golems. */
final class FirelordEliteCues {
    private static final double[] UNLOCK_SPEEDS = {0.3, 0.5, 0.7};
    private final ServerWorld world;
    private final FirelordVisuals visuals;

    FirelordEliteCues(ServerWorld world, FirelordVisuals visuals) {
        this.world = world;
        this.visuals = visuals;
    }

    void blocked(Vec3d feet) {
        Vec3d at = feet.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 12, 6, 0.2, 0.4, 0.2, 0.08);
        visuals.sound(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, at, 1.5f, 2);
    }

    void unlock(Vec3d feet) {
        Vec3d at = feet.add(0, 5, 0);
        visuals.sound(SoundEvents.BLOCK_BELL_USE, SoundCategory.HOSTILE, at, 3, 0);
        visuals.sound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.HOSTILE, at, 3, 0);
        visuals.sound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.HOSTILE, at, 3, 0);
        visuals.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.HOSTILE, at, 3, 2);
        visuals.sound(SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, at, 3, 0);
        for (double speed : UNLOCK_SPEEDS) {
            for (int step = 0; step < 63; step++) {
                double angle = 2 * Math.PI * step / 63;
                double x = Math.round(Math.sin(angle) * 10_000) / 10_000.0;
                double z = Math.round(Math.cos(angle) * 10_000) / 10_000.0;
                PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 0, visuals.fewerChance(0), x, 0, z, speed);
            }
        }
    }

    void link(Vec3d golem, Vec3d to, ParticleEffect particle) {
        Vec3d from = golem.add(0, 1.7, 0);
        Vec3d step = FirelordVisuals.aim(to.subtract(from)).forward().multiply(0.5);
        for (int part = 0; part < 56 && from.squaredDistanceTo(to) > 0.6 * 0.6; part++) {
            PlParticles.otherLevels(world, particle, from, 1, visuals.fewerChance(1), 100_000);
            from = from.add(step);
        }
    }

    void death(Vec3d feet) {
        Vec3d lower = feet.add(0, 1, 0);
        for (int index = 0; index < 3; index++) {
            var lightning = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (lightning != null) {
                lightning.setPosition(lower);
                world.spawnEntity(lightning);
            }
        }
        point(ParticleTypes.FLASH, lower);
        point(ParticleTypes.EXPLOSION_EMITTER, lower);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, lower, 60, 30, 0.8, 1, 0.8, 0.2);
        Vec3d upper = feet.add(0, 4.05, 0);
        point(ParticleTypes.FLASH, upper);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, upper, 20, 10, 0.5);
        PlParticles.otherLevels(world, ParticleTypes.FIREWORK, upper, 20, 10, 0.5);
    }

    void point(ParticleEffect particle, Vec3d at) {
        PlParticles.otherLevels(world, particle, at, 1, visuals.fewerChance(1), 0);
    }
}
