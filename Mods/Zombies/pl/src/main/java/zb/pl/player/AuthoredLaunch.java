package zb.pl.player;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;

/** Reconstructs the old player_motion impulse without teleporting the player to its temporary blast site. */
final class AuthoredLaunch {
    private static final int BURST_STEP = 8_000;
    // The first six entries of the authored cosecant table use explicit values.
    private static final int[] NEAR_HORIZONTAL_COSECANT = {10_000_000, 5_729_580, 2_864_790, 1_909_860, 1_432_390, 1_145_920};

    private AuthoredLaunch() {}

    static Vec3d velocity(Vec3i launch, Vec3d position, double eyeHeight) {
        int x = Math.abs(launch.getX());
        int y = Math.abs(launch.getY());
        int z = Math.abs(launch.getZ());
        int angle = angle(x, y, z);
        // The old magnitude lookup swaps a horizontal axis into Y when the launch is flat.
        int vertical = y;
        if (y == 0) vertical = x == 0 ? z : x;
        int strength = vertical * cosecant(angle) / 1_000;

        int elevation = y == 0 ? 0 : angle;
        double radians = Math.toRadians(elevation / 100.0);
        int sine = elevation == 3_000 ? 500 : MathHelper.floor(1_000 * Math.sin(radians));
        if (launch.getY() < 0) sine = -sine;
        // The authored table uses the three vanilla eye heights, in hundredths of a block.
        int eye = eyeHeight <= 0.41 ? 40 : eyeHeight <= 1.27 ? 127 : 162;
        int cosine = MathHelper.floor(10_000 * Math.cos(radians));
        int verticalOffset = Math.floorDiv(sine * eye, 10);

        // Recreate the original additive bursts using the same origin and vanilla float angle lookup.
        Vec3d feet = position.add(0, 10_000, 0);
        Vec3d eyes = feet.add(0, eyeHeight, 0);
        Vec3d aim = feet.add(launch.getX() * 0.0001, launch.getY() * 0.0001, launch.getZ() * 0.0001).subtract(feet);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(aim.z, aim.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = pitch(aim.x, aim.y, aim.z);
        float bearing = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float incline = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(incline);
        Vec3d axis = new Vec3d(MathHelper.cos(bearing) * horizontal, MathHelper.sin(incline), MathHelper.sin(bearing) * horizontal);

        int bursts = strength / BURST_STEP;
        int remainder = strength % BURST_STEP;
        Vec3d full = burst(feet, eyes, axis, distance(BURST_STEP, eye, cosine, verticalOffset));
        Vec3d last = burst(feet, eyes, axis, distance(remainder, eye, cosine, verticalOffset));
        return full.multiply(bursts).add(last);
    }

    private static int angle(int x, int y, int z) {
        if (y != 0) return hundredths(x, y, z);
        if (x != 0) return hundredths(0, x, z);
        return 9_000;
    }

    private static int hundredths(int x, int y, int z) {
        return Math.clamp(MathHelper.floor(-(double) pitch(x * 0.1, y * 0.1, z * 0.1) * 100), 0, 9_000);
    }

    private static float pitch(double x, double y, double z) {
        return MathHelper.wrapDegrees((float) (-MathHelper.atan2(y, Math.sqrt(x * x + z * z)) * MathHelper.DEGREES_PER_RADIAN));
    }

    private static int cosecant(int angle) {
        return angle < NEAR_HORIZONTAL_COSECANT.length ? NEAR_HORIZONTAL_COSECANT[angle]
                : MathHelper.floor(1_000 / Math.sin(Math.toRadians(angle / 100.0)));
    }

    private static double distance(int strength, int eye, int cosine, int verticalOffset) {
        int distance = (10_000 - strength) * 12;
        int quotient = cosine * eye * 10 / distance;
        int projected = MathHelper.floor(Math.sqrt(1_000_000 - quotient * quotient));
        return -(distance * projected / 1_000 + verticalOffset) * 0.0001;
    }

    private static Vec3d burst(Vec3d feet, Vec3d eyes, Vec3d axis, double distance) {
        Vec3d center = eyes.add(axis.multiply(distance));
        double strength = Math.max(0, 1 - feet.distanceTo(center) / 12);
        return eyes.subtract(center).normalize().multiply(strength);
    }
}
