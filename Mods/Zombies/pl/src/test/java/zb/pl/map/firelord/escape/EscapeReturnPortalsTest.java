package zb.pl.map.firelord.escape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class EscapeReturnPortalsTest {
    @Test
    void retainsTheTwoAxesAndTheAuthoredTwentyFrameEllipse() {
        var red = EscapeReturnPortals.Portal.RED;
        var purple = EscapeReturnPortals.Portal.PURPLE;
        assertEquals(new Vec3d(388.5, 116.45, 288.5), red.frame(0));
        assertEquals(new Vec3d(388.5, 116.36435, 288.80902), red.frame(1));
        assertEquals(new Vec3d(388.5, 114.7, 289.5), red.frame(5));
        assertEquals(new Vec3d(388.5, 112.95, 288.5), red.frame(10));
        assertEquals(new Vec3d(388.5, 114.7, 287.5), red.frame(15));
        assertEquals(new Vec3d(377.5, 116.45, 299.5), purple.frame(0));
        assertEquals(new Vec3d(377.80902, 116.36435, 299.5), purple.frame(1));
        assertEquals(new Vec3d(378.5, 114.7, 299.5), purple.frame(5));
        assertEquals(new Vec3d(377.5, 112.95, 299.5), purple.frame(10));
        assertEquals(new Vec3d(376.5, 114.7, 299.5), purple.frame(15));
        assertEquals(new Vec3d(377.19098, 116.36435, 299.5), purple.frame(19));
    }

    @Test
    void bothGhastRoutesEndAtTheCenterOfTheSharedRoom() {
        var center = new Vec3d(377.5, 116, 288.5);
        for (int endpoint : new int[]{601, 701}) {
            var node = EscapeLayout.PL.route().get(endpoint);
            assertEquals(center, node.point());
            assertEquals(-1, node.next());
        }
        var atCenter = Box.of(center, 1, 1, 1);
        assertFalse(EscapeReturnPortals.Portal.RED.touches(atCenter));
        assertFalse(EscapeReturnPortals.Portal.PURPLE.touches(atCenter));
    }

    @Test
    void thePlayerBodyMayEnterBeforeItsFeetCrossTheEdge() {
        var red = EscapeReturnPortals.Portal.RED;
        var purple = EscapeReturnPortals.Portal.PURPLE;
        assertTrue(red.touches(new Box(387.3, 112, 288.2, 387.9, 113.8, 288.8)));
        assertFalse(red.touches(new Box(387, 112, 288.2, 387.6, 113.8, 288.8)));
        assertTrue(purple.touches(new Box(377.2, 112, 298.25, 377.8, 113.8, 298.85)));
        assertFalse(purple.touches(new Box(377.2, 112, 298, 377.8, 113.8, 298.6)));
    }
}
