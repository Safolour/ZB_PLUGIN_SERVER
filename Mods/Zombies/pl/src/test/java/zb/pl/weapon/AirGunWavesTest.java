package zb.pl.weapon;

import zb.pl.weapon.AirGunWaves;

import zb.pl.weapon.GunKnockback;
import zb.pl.weapon.GunRayAim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

class AirGunWavesTest {
    private static final Vec3d FORWARD = new Vec3d(0, 0, 1);

    @Test void checksBothTheFiveBlockSphereAndTheThreeDimensionalSector() {
        assertNotNull(AirGunWaves.pushOrigin(Vec3d.ZERO, FORWARD, new Vec3d(0, 0, 5)));
        assertNull(AirGunWaves.pushOrigin(Vec3d.ZERO, FORWARD, new Vec3d(0, 0, 5.001)));
        assertNotNull(AirGunWaves.pushOrigin(Vec3d.ZERO, FORWARD, new Vec3d(3.6, 0, 1.2)));
        assertNull(AirGunWaves.pushOrigin(Vec3d.ZERO, FORWARD, new Vec3d(3.6, 0, 0.45)));
        assertNull(AirGunWaves.pushOrigin(Vec3d.ZERO, FORWARD, new Vec3d(0, 4.5, 0.25)));
    }

    @Test void theWavePushUsesTheOffsetProbePosition() {
        var at = new Vec3d(300.5004314321086, 147.62000000476837, 150);
        var forward = GunRayAim.localForward(-0.000008f, 0);
        var origin = AirGunWaves.pushOrigin(at, forward, new Vec3d(300.5, 146.6, 151.5));
        assertNotNull(origin);
        var velocity = GunKnockback.velocity(origin, at, 250, 0);
        assertEquals(0, velocity.x, 1e-12);
        assertEquals(-0.1625, velocity.y, 1e-12);
        assertEquals(0.60625, velocity.z, 1e-12);
    }
}
