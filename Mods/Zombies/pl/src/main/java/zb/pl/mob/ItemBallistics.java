package zb.pl.mob;

import net.minecraft.util.math.Vec3d;

/** Solves the original throw velocity for vanilla item gravity and drag. */
final class ItemBallistics {
    private ItemBallistics() { }

    static Vec3d velocity(Vec3d from, Vec3d target, int ticks) {
        double factor = 0.02 / (1 - Math.pow(0.98, ticks));
        return new Vec3d(delta(target.x, from.x) * factor,
                (delta(target.y, from.y) + 2 * (ticks - 1)) * factor - 1.96,
                delta(target.z, from.z) * factor);
    }

    private static double delta(double destination, double origin) {
        return (Math.floor(destination * 10_000) - Math.floor(origin * 10_000)) / 10_000;
    }
}
