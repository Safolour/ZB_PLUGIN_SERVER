package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchNotices;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Room-owned nuclear rays, which continue past the disappearance of the firing creeper. */
final class NuclearRadiation {
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final List<Ray> rays = new ArrayList<>();
    private final Map<UUID, Integer> exposure = new HashMap<>();

    NuclearRadiation(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    void release(Vec3d at) {
        for (int yaw = 0; yaw < 360; yaw += 10) rays.add(new Ray(at, FunctionLaserEffects.forward(yaw, 0)));
    }

    void tick(List<ServerPlayerEntity> active) {
        exposure.replaceAll((id, time) -> time - 1);
        exposure.values().removeIf(time -> time <= 0);
        if (rays.isEmpty()) return;
        Map<ServerPlayerEntity, Integer> touched = new HashMap<>();
        rays.removeIf(ray -> ray.advance(active, touched));
        for (var player : active) {
            var amount = touched.get(player);
            if (amount == null) continue;
            damage.accept(player, amount);
        }
    }

    void clear() {
        rays.clear();
        exposure.clear();
    }

    private static void record(Map<ServerPlayerEntity, Integer> touched, ServerPlayerEntity player, int amount) {
        if (!touched.containsKey(player)) MatchNotices.radiationFlash(player);
        touched.merge(player, amount, Math::max);
    }

    private final class Ray {
        private Vec3d at;
        private final Vec3d forward;
        private int age;

        Ray(Vec3d at, Vec3d forward) {
            this.at = at;
            this.forward = forward;
        }

        boolean advance(List<ServerPlayerEntity> active, Map<ServerPlayerEntity, Integer> touched) {
            ++age;
            var center = at.add(0, 1, 0);
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, false, false, center.x, center.y, center.z, 0, 0, 0, 0, 0);
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) {
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, false, false, center.x, center.y, center.z, 3, 0, 3, 0, 0);
                return true;
            }
            for (var player : active) {
                if (!player.isAlive() || player.isSpectator()) continue;
                double distance = player.squaredDistanceTo(at);
                if (distance <= 100) {
                    for (int level = 0; level <= 3; level++) {
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, (5 - level) * 20, level));
                    }
                }
                if (distance <= 9 && exposure.putIfAbsent(player.getUuid(), 20) == null) record(touched, player, 10_000);
                if (age == 35 && distance <= 10_000) record(touched, player, 500);
            }
            at = at.add(forward);
            return age >= 35;
        }
    }
}
