package zb.pl.mob.boss;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** World position and the vanilla local-coordinate axes used by Lamda's skills. */
record LamdaPose(Vec3d at, float yaw, float pitch) {
    LamdaPose facing(Vec3d target) {
        Vec3d delta = target.subtract(at);
        float nextYaw = (float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        float nextPitch = (float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN);
        return new LamdaPose(at, MathHelper.wrapDegrees(nextYaw), MathHelper.wrapDegrees(nextPitch));
    }

    LamdaPose horizontal() { return new LamdaPose(at, yaw, 0); }

    Vec3d forward(double distance) { return at.add(axis(-pitch).multiply(distance)); }

    Vec3d offset(double left, double up, double forward) {
        Vec3d ahead = axis(-pitch);
        Vec3d above = axis(90 - pitch);
        Vec3d offset = ahead.multiply(forward).add(above.multiply(up)).subtract(ahead.crossProduct(above).multiply(left));
        return at.add(offset);
    }

    private Vec3d axis(float elevation) {
        float azimuth = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float angle = elevation * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(angle);
        return new Vec3d(MathHelper.cos(azimuth) * horizontal, MathHelper.sin(angle), MathHelper.sin(azimuth) * horizontal);
    }
}
