package zb.pl.map.origin;

import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.weapon.FunctionLaserEffects;

/** Common coordinate and target selection used by the two R70 fighters. */
final class OriginTargeting {
    private OriginTargeting() {}

    static ServerPlayerEntity nearest(List<ServerPlayerEntity> active, Vec3d from, double distance) {
        return active.stream().filter(player -> player.squaredDistanceTo(from) <= distance * distance)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(from))).orElse(null);
    }

    record Rotation(float yaw, float pitch) {
        static Rotation facing(Vec3d from, Vec3d to) {
            var delta = to.subtract(from);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            return new Rotation(yaw, pitch);
        }
    }

    static float yaw(Vec3d from, Vec3d to) {
        return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z));
    }

    static float pitch(Vec3d direction) {
        return (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalLength()));
    }

    static void face(LivingEntity body, Vec3d to) {
        float yaw = yaw(body.getPos(), to);
        body.setYaw(yaw);
        body.setHeadYaw(yaw);
        body.setBodyYaw(yaw);
    }

    static boolean meleeHits(ServerWorld world, Vec3d start, ServerPlayerEntity player) {
        var facing = Rotation.facing(start, player.getEyePos());
        var stride = FunctionLaserEffects.forward(facing.yaw(), facing.pitch()).multiply(0.25);
        var sample = start;
        for (int step = 0; step <= 12; step++) {
            var state = world.getBlockState(BlockPos.ofFloored(sample));
            if (!state.isIn(BlockTags.REPLACEABLE) && !state.isOf(Blocks.WATER)) return false;
            if (player.squaredDistanceTo(sample.subtract(0, 1.62, 0)) <= 0.35 * 0.35
                    || player.squaredDistanceTo(sample.subtract(0, 1.27, 0)) <= 0.35 * 0.35
                    || player.squaredDistanceTo(sample.subtract(0, 0.4, 0)) <= 0.35 * 0.35) return true;
            sample = sample.add(stride);
        }
        return false;
    }
}
