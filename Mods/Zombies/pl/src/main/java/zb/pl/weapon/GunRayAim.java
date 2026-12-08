package zb.pl.weapon;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Directions before and after the original ray advanced from the muzzle. */
public record GunRayAim(Vec3d first, Vec3d forward) {
    public static GunRayAim straight(Vec3d eye, float yaw, float pitch) {
        return fromOffset(eye, localForward(yaw, pitch));
    }

    public static GunRayAim spread(Vec3d eye, float yaw, float pitch, double sideways, double vertical) {
        Vec3d look = localForward(yaw, pitch);
        Vec3d up = localForward(yaw, pitch - 90);
        Vec3d left = look.crossProduct(up).negate();
        Vec3d offset = look.add(up.multiply(vertical)).add(left.multiply(sideways));
        return fromOffset(eye, offset);
    }

    private static GunRayAim fromOffset(Vec3d eye, Vec3d offset) {
        // The first contact uses the command's facing. Movement starts with the marker's resulting rotation.
        var first = facing(eye, offset).forward();
        return new GunRayAim(first, facing(eye, first).forward());
    }

    public static Rotation facing(Vec3d eye, Vec3d direction) {
        return lookAt(eye, eye.add(direction));
    }

    public static Rotation lookAt(Vec3d from, Vec3d point) {
        Vec3d delta = point.subtract(from);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        return new Rotation(yaw, pitch);
    }

    public record Rotation(float yaw, float pitch) {
        public Vec3d forward() { return localForward(yaw, pitch); }
    }

    public static Vec3d localForward(float yaw, float pitch) {
        float bearing = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float elevation = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(elevation);
        return new Vec3d(MathHelper.cos(bearing) * horizontal, MathHelper.sin(elevation), MathHelper.sin(bearing) * horizontal);
    }
}
