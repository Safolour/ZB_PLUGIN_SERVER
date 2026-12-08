package zb.pl.mob;

import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Cradle charges on its navigation target and casts a single sampled Death Eye. */
final class CreationCradle {
    private static final double[] TRAIL_OFFSETS = {1, 0.25, 0.5, 0.75};
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;

    CreationCradle(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    int tick(MobEntity body, int charge, List<ServerPlayerEntity> active) {
        if (!(body.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)) return charge;
        double distance = target.squaredDistanceTo(body);
        if (distance > 100) return charge;
        if (distance <= 9) body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false));
        if (++charge <= 50) return charge;
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1, false, false));
        var feet = body.getPos();
        var cue = feet.add(FunctionLaserEffects.localOffset(body.getYaw(), body.getPitch(), 1.5, 0.5));
        full(ParticleTypes.FLASH, cue, 1);
        full(ParticleTypes.LAVA, cue, 2);
        full(ParticleTypes.EXPLOSION, cue, 1);
        full(ParticleTypes.TRIAL_SPAWNER_DETECTION, cue, 3);
        ArenaSound.at(world, feet, SoundEvents.ENTITY_DOLPHIN_DEATH, SoundCategory.RECORDS, 2, 1);
        var targetFeet = target.getPos();
        var from = feet.add(FunctionLaserEffects.localOffset(feet, targetFeet, 1.5, 0.5));
        trace(from, FunctionLaserEffects.face(feet, targetFeet), active);
        return 0;
    }

    private void trace(Vec3d sample, Vec3d forward, List<ServerPlayerEntity> active) {
        int remaining = 16;
        boolean blocked = false;
        while (remaining > 0) {
            for (double offset : TRAIL_OFFSETS) full(ParticleTypes.ENCHANT, sample.add(forward.multiply(offset)), 1);
            if (!blocked && !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(sample)))) {
                blocked = true;
                remaining = 3;
            }
            if (!blocked) {
                for (var player : active) {
                    if (!eligible(player) || player.squaredDistanceTo(sample) > 4) continue;
                    damage.accept(player, 80);
                    remaining = 3;
                }
            }
            // The current sample is the first of the three steps, leaving two trailing visuals.
            --remaining;
            sample = sample.add(forward);
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return player.isAlive() && player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    private void full(ParticleEffect particle, Vec3d at, int count) {
        PlParticles.otherLevels(world, particle, at, count, -1, 0);
    }
}
