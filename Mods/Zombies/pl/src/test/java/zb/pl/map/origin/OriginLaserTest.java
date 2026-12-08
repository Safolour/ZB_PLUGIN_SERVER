package zb.pl.map.origin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class OriginLaserTest {
    private static final Vec3d FORWARD = new Vec3d(0, 0, 1);

    @Test
    void checksSpheresOnTheHalfBlockSamplesRatherThanACapsule() {
        assertTrue(OriginLaser.touches(new Vec3d(1.19, 0, 6), Vec3d.ZERO, FORWARD));
        assertFalse(OriginLaser.touches(new Vec3d(1.19, 0, 6.25), Vec3d.ZERO, FORWARD));
    }

    @Test
    void keepsTheVerticalAndLastSampleBounds() {
        assertTrue(OriginLaser.touches(new Vec3d(0, 1.2, 12), Vec3d.ZERO, FORWARD));
        assertFalse(OriginLaser.touches(new Vec3d(0, 1.201, 12), Vec3d.ZERO, FORWARD));
        assertTrue(OriginLaser.touches(new Vec3d(0, 0, 48.69), Vec3d.ZERO, FORWARD));
        assertFalse(OriginLaser.touches(new Vec3d(0, 0, 48.71), Vec3d.ZERO, FORWARD));
    }
}
