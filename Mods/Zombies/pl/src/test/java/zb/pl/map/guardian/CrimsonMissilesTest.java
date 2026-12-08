package zb.pl.map.guardian;

import java.util.List;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CrimsonMissilesTest {
    @Test
    void threeAuthoredVolleysUseDifferentYawOffsets() {
        assertEquals(List.of(0, 10, -10), CrimsonMissiles.offsets(20));
        assertEquals(List.of(5, -5, 15, -15), CrimsonMissiles.offsets(40));
        assertEquals(List.of(0, 10, -10, 20, -20), CrimsonMissiles.offsets(60));
        assertEquals(List.of(), CrimsonMissiles.offsets(70));
    }

    @Test
    void missilesLeaveAtThePhaseHeightAndAimOnAHorizontalPlane() {
        Vec3d origin = new Vec3d(300, 91, 150);
        assertEquals(new Vec3d(300, 92.25, 150), CrimsonMissiles.launchPoint(origin, 0));
        assertEquals(new Vec3d(300, 91.7, 150), CrimsonMissiles.launchPoint(origin, 3));
        assertEquals(-90, CrimsonMissiles.aim(origin, origin.add(9, 10, 0)));
        assertEquals(-46, CrimsonMissiles.aim(origin, origin.add(10, -6, 9.99)));
    }
}
