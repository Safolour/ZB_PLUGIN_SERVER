package zb.pl.map.guardian;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WarpedAttractTest {
    @Test
    void shrinksItsTwoBoundariesAndReachesTheCenterAtEightyTicks() {
        var initial = WarpedAttract.shell(8);
        assertEquals(new GuardianRingBand(144, 2), initial);
        assertFalse(initial.contains(Vec3d.ZERO, new Vec3d(2, 0, 0)));
        assertEquals(new GuardianRingBand(142, 158), WarpedAttract.shell(9));
        assertEquals(new GuardianRingBand(10, 26), WarpedAttract.shell(75));
        assertTrue(WarpedAttract.shell(80).contains(Vec3d.ZERO, Vec3d.ZERO));
    }

    @Test
    void pullUsesLiveCasterBearingAndAuthoredQuantization() {
        assertEquals(new Vec3d(-0.8, 0.02, 0), WarpedAttract.impulse(new Vec3d(8, 0, 0), Vec3d.ZERO));
        assertEquals(new Vec3d(0, 0.02, 0.8), WarpedAttract.impulse(new Vec3d(0, 0, 3), new Vec3d(0, 0, 20)));
        Vec3d delta = WarpedAttract.impulse(new Vec3d(9, 2, 9), new Vec3d(3, 5, 3));
        assertEquals(delta.x, delta.z, 0.0001);
        assertTrue(delta.horizontalLength() < 0.8);

        // This oblique sample is taken from the original attract/damage commands.
        Vec3d caster = new Vec3d(300.5, 314, 150.5);
        assertEquals(new Vec3d(-0.7607, 0.02, 0.2434),
                WarpedAttract.impulse(caster.add(13.4175, -0.8125, -4.2923), caster));
    }
}
