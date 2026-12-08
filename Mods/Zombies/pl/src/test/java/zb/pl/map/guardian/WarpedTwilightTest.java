package zb.pl.map.guardian;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WarpedTwilightTest {
    @Test
    void firesEveryTenTicksExceptEachThirdBeat() {
        assertFalse(WarpedTwilight.beamsAt(30));
        assertFalse(WarpedTwilight.beamsAt(39));
        assertTrue(WarpedTwilight.beamsAt(40));
        assertTrue(WarpedTwilight.beamsAt(50));
        assertFalse(WarpedTwilight.beamsAt(60));
        assertTrue(WarpedTwilight.beamsAt(70));
    }

    @Test
    void laterTransitionSchedulesReplaceTheEarlierRepeat() {
        assertEquals(new WarpedTwilight.Cue(2, 85.7), WarpedTwilight.transitionCue(2, 180));
        assertNull(WarpedTwilight.transitionCue(2, 300));
        assertEquals(new WarpedTwilight.Cue(2, 85.7), WarpedTwilight.transitionCue(2, 420));
        assertEquals(new WarpedTwilight.Cue(2, 87.7), WarpedTwilight.transitionCue(2, 1018));
        assertEquals(new WarpedTwilight.Cue(3, 89.7), WarpedTwilight.transitionCue(3, 160));
        assertNull(WarpedTwilight.transitionCue(3, 838));
        assertEquals(new WarpedTwilight.Cue(3, 91.7), WarpedTwilight.transitionCue(3, 938));
    }

    @Test
    void routeUsesBlockCentersAndRelativeSides() {
        var left = new WarpedTwilight.Route(290, 131, 0, true);
        var right = new WarpedTwilight.Route(290, 131, 0, false);
        assertEquals(new Vec3d(290.5, 87.7, 131.5), left.origin(87.7));
        assertEquals(0, left.forward().distanceTo(new Vec3d(0, 0, 1)), 1e-8);
        assertEquals(0, left.drift().distanceTo(new Vec3d(0.1, 0, 0)), 1e-8);
        assertEquals(0, right.drift().distanceTo(new Vec3d(-0.1, 0, 0)), 1e-8);
    }
}
