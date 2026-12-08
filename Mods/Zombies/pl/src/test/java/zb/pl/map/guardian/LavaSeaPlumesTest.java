package zb.pl.map.guardian;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LavaSeaPlumesTest {
    @Test
    void countsOnlyBattleTicksAndCarriesTheClockAcrossTransitions() {
        var cadence = new LavaSeaPlumes.Cadence();
        for (int n = 0; n < 20; n++) assertFalse(cadence.tick(true));
        for (int n = 0; n < 700; n++) assertFalse(cadence.tick(false));
        assertTrue(cadence.tick(true));
        for (int n = 0; n < 20; n++) assertFalse(cadence.tick(true));
        assertTrue(cadence.tick(true));
    }

    @Test
    void matchesFiveMarkerHeightsAndCompletesItsArcOnTickFortyFive() {
        var site = new BlockPos(300, 91, 152);
        int[] heights = {92, 88, 84, 88, 92};
        for (int i = 0; i < heights.length; i++) {
            assertEquals(new Vec3d(300.5, heights[i], 152.5), LavaSeaPlumes.markerPosition(site, i));
        }

        Vec3d origin = LavaSeaPlumes.markerPosition(site, 0);
        assertEquals(new Vec3d(300.5, 92, 155.5), LavaSeaPlumes.point(origin, 0, 3, 1));
        Vec3d high = LavaSeaPlumes.point(origin, 0, 3, 23);
        assertEquals(95, high.y, 0.003);
        assertEquals(152.6047, high.z, 0.001);
        Vec3d last = LavaSeaPlumes.point(origin, 0, 3, LavaSeaPlumes.LIFETIME);
        assertEquals(92.2093, last.y, 0.002);
        assertEquals(149.5073, last.z, 0.002);
    }
}
