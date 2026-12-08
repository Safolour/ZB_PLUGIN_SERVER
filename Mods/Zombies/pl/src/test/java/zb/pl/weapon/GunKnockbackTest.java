package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

class GunKnockbackTest {
    private static final Vec3d SHOOTER_EYE = new Vec3d(300.5, 147.62, 145.5);
    private static final Vec3d TARGET_FEET = new Vec3d(300.5, 146.6, 151.5);

    @Test void samplesDirectionFromTheTargetFeetToTheShooterEye() {
        assertVelocity(new Vec3d(0.24, -0.08, 0.435), new Vec3d(303.35, 146.6, 150.75), 200, 0);
        assertVelocity(new Vec3d(0, -0.235, 0.445), new Vec3d(300.5, 144.4, 151.5), 200, 0);
    }

    @Test void supportsResistanceOutsideTheVanillaAttributeRange() {
        assertVelocity(new Vec3d(0, -0.04, 0.2475), TARGET_FEET, 200, 50);
        assertVelocity(new Vec3d(0, -0.4, 2.475), TARGET_FEET, 200, -400);
        assertVelocity(new Vec3d(0, 0.08, -0.495), TARGET_FEET, 200, 200);
    }

    @Test void zeroForceAndCompleteResistanceDoNotSetMotion() {
        assertVelocity(Vec3d.ZERO, TARGET_FEET, 0, 0);
        assertVelocity(Vec3d.ZERO, TARGET_FEET, 200, 100);
    }

    private static void assertVelocity(Vec3d expected, Vec3d feet, int force, int resistance) {
        var actual = GunKnockback.velocity(feet, SHOOTER_EYE, force, resistance);
        assertEquals(expected.x, actual.x, 1e-12);
        assertEquals(expected.y, actual.y, 1e-12);
        assertEquals(expected.z, actual.z, 1e-12);
    }
}
