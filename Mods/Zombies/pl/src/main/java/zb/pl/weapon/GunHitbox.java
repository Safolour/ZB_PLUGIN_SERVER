package zb.pl.weapon;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** The original entity selectors for bullet samples and head checks. */
public final class GunHitbox {
    private static final double EDGE = 3.0 / 16;
    private static final double SMALL_EDGE = 5.0 / 16;
    private GunHitbox() { }

    public static boolean touches(Vec3d point, Box target, boolean small, boolean extendsAboveBody) {
        if (extendsAboveBody) {
            double extraHeight = 4;
            return inside(point.x, target.minX - EDGE, target.maxX + EDGE)
                    && inside(point.y, target.minY, target.maxY + extraHeight)
                    && inside(point.z, target.minZ - EDGE, target.maxZ + EDGE);
        }
        if (!small) {
            return inside(point.x, target.minX - EDGE, target.maxX + EDGE)
                    && inside(point.y, target.minY, target.maxY)
                    && inside(point.z, target.minZ - EDGE, target.maxZ + EDGE);
        }
        // The small-target selector uses the same X offset on both halves. The initial one-block
        // candidate box caps its longer side at half a block. Regular selectors also run on it.
        return inside(point.x, target.minX - 0.5, target.maxX + SMALL_EDGE)
                && inside(point.y, target.minY, target.maxY)
                && inside(point.z, target.minZ - SMALL_EDGE, target.maxZ + SMALL_EDGE);
    }

    public record SideProbe(boolean first, boolean second) {}

    /** The music gun's two selector halves at an already offset side sample. */
    public static SideProbe musicSide(Vec3d point, Box target, boolean small, boolean extendsAboveBody) {
        double extension = extendsAboveBody ? 4 : 0;
        boolean first = target.intersects(point.x - EDGE, point.y - 1 - extension, point.z - EDGE,
                point.x + 1 - EDGE, point.y, point.z + 1 - EDGE);
        boolean second = target.intersects(point.x - 1 + EDGE, point.y - extension, point.z - 1 + EDGE,
                point.x + EDGE, point.y + 1, point.z + EDGE);
        if (small) {
            first |= target.intersects(point.x - SMALL_EDGE, point.y - 1, point.z - SMALL_EDGE,
                    point.x + 1 - SMALL_EDGE, point.y, point.z + 1 - SMALL_EDGE);
            second |= target.intersects(point.x - SMALL_EDGE, point.y, point.z - 1 + SMALL_EDGE,
                    point.x + 1 - SMALL_EDGE, point.y + 1, point.z + SMALL_EDGE);
        }
        return new SideProbe(first, second);
    }

    public static boolean headshot(Vec3d point, Vec3d direction, Box target, boolean small, boolean giantHead) {
        if (giantHead) {
            // The giant selector checks whether any of its body is still two blocks above contact.
            return !target.intersects(point.x - 0.5, point.y + 2, point.z - 0.5,
                    point.x + 0.5, point.y + 8, point.z + 0.5);
        }
        double head = target.minY + (small ? 0.72 : 1.5);
        for (int i = 0; i <= 8; i++) {
            Vec3d sample = point.add(direction.multiply(i * 0.125));
            if (sample.y > head && touches(sample, target, false, false)) return true;
        }
        return false;
    }

    public static boolean suppressesRisingHeadshot(Vec3d targetFeet, Vec3d shooterEye, Vec3d shooterLook) {
        return targetFeet.subtract(shooterEye).normalize().squaredDistanceTo(shooterLook) <= 0.25;
    }

    private static boolean inside(double value, double min, double max) { return value > min && value < max; }
}
