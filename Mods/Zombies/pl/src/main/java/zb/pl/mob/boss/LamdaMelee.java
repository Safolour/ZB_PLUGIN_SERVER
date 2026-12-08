package zb.pl.mob.boss;

import java.util.List;
import java.util.function.ObjIntConsumer;
import java.util.function.Supplier;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.GameMode;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** The two fist sweeps use the last published left-arm locator from the authored animation. */
final class LamdaMelee {
    private static final int HIT_RADIUS_SQUARED = 16;
    private static final int DAMAGE_TENTHS = 250;
    private static final int POSITION_UNITS = 30_000;

    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final PlayerMotion.Launches launches;
    private final Supplier<List<LamdaArm>> arms;

    LamdaMelee(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage, PlayerMotion.Launches launches,
               Supplier<List<LamdaArm>> arms) {
        this.world = world;
        this.damage = damage;
        this.launches = launches;
        this.arms = arms;
    }

    void tick(int beat, Vec3d source, List<ServerPlayerEntity> active) {
        if (beat == 17) {
            ArenaSound.at(world, source, SoundEvents.ITEM_TRIDENT_THROW.value(), SoundCategory.HOSTILE, 2, 0);
        }
        if (beat != 20 && beat != 25) return;
        // The original hit function visits every current Lamda rig, including an idle second boss.
        for (LamdaArm arm : arms.get()) {
            LamdaPose fist = arm.fist();
            Vec3d center = fist.forward(1);
            for (var player : active) {
                if (player.getWorld() != world || !player.isAlive() || player.interactionManager.getGameMode() != GameMode.ADVENTURE
                        || player.squaredDistanceTo(center) > HIT_RADIUS_SQUARED) continue;
                hit(player, fist.at());
            }
        }
    }

    private void hit(ServerPlayerEntity player, Vec3d knuckles) {
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2, false, true));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
        Vec3d at = player.getPos();
        ArenaSound.at(world, at, SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.HOSTILE, 2, 0);
        ArenaSound.at(world, at, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 2, 1.5f);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at.add(0, 1, 0), 2, 2, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 10, -1, 0.2);
        launches.enqueue(player, launch(at, knuckles));
        damage.accept(player, DAMAGE_TENTHS);
    }

    static Vec3i launch(Vec3d player, Vec3d knuckles) {
        return new Vec3i(delta(player.x, knuckles.x), delta(player.y, knuckles.y) + 5_000, delta(player.z, knuckles.z));
    }

    private static int delta(double position, double knuckle) {
        return MathHelper.floor(position * POSITION_UNITS) - MathHelper.floor(knuckle * POSITION_UNITS);
    }

}
