package zb.pl.map.guardian;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The local coordinate frame shared by the R30 guardian's aimed projectiles. */
record GuardianAim(float yaw, float pitch) {
    static GuardianAim toward(Vec3d from, Vec3d to) {
        var delta = to.subtract(from);
        float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        float pitch = (float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN);
        return new GuardianAim(MathHelper.wrapDegrees(yaw), MathHelper.wrapDegrees(pitch));
    }

    Vec3d offset(double left, double up, double forward) {
        float yawRadians = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float pitchRadians = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float upRadians = (90 - pitch) * MathHelper.RADIANS_PER_DEGREE;
        float x = MathHelper.cos(yawRadians), z = MathHelper.sin(yawRadians);
        float forwardCos = MathHelper.cos(pitchRadians), upCos = MathHelper.cos(upRadians);
        var ahead = new Vec3d(x * forwardCos, MathHelper.sin(pitchRadians), z * forwardCos);
        var above = new Vec3d(x * upCos, MathHelper.sin(upRadians), z * upCos);
        return ahead.multiply(forward).add(above.multiply(up)).subtract(ahead.crossProduct(above).multiply(left));
    }
}
