package zb.pl.mob;

import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Quell sweeps a short line at an authored random elevation and strikes its navigation target. */
final class CreationQuell {
    private static final DustColorTransitionParticleEffect SWEEP = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 0.8f);
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;

    CreationQuell(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    int tick(MobEntity body, int charge, List<ServerPlayerEntity> active) {
        if (++charge <= 30) return charge;
        if (!(body.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !target.isAlive()
                || target.isSpectator() || target.squaredDistanceTo(body) > 9) return 0;
        var feet = body.getPos();
        float yaw = body.getYaw();
        var origin = feet.add(FunctionLaserEffects.localOffset(yaw, body.getPitch(), 1.5, 1));
        var direction = FunctionLaserEffects.forward(yaw + 90, world.getRandom().nextBetween(-90, 90));
        for (int sample = 0; sample <= 9; sample++) {
            PlParticles.otherLevels(world, SWEEP, origin.add(direction.multiply(sample / 10.0)), 1, -1, 0);
        }
        for (int sample = 1; sample <= 9; sample++) {
            PlParticles.otherLevels(world, SWEEP, origin.add(direction.multiply(-sample / 10.0)), 1, -1, 0);
        }
        ArenaSound.at(world, feet, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.RECORDS, 1.5f, 1);
        ArenaSound.at(world, feet, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.RECORDS, 1.5f, 2);
        ArenaSound.at(world, feet, SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.RECORDS, 1.5f, 2);
        damage.accept(target, 150);
        return 0;
    }
}
