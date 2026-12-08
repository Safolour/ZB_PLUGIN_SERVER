package zb.pl.map.guardian;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LavaTransitionTest {
    @Test
    void usesBothHalfTidesForEachRise() {
        assertRise(LavaTransition.firstRise(2), 83, 6, false, 100, 180, 280, 298);
        assertRise(LavaTransition.secondRise(2), 85, 5, true, 598, 678, 778, 796);
        assertRise(LavaTransition.firstRise(3), 87, 4, false, 100, 160, 260, 278);
        assertRise(LavaTransition.secondRise(3), 89, 3, true, 578, 638, 738, 756);
    }

    private static void assertRise(LavaTransition.Rise rise, int base, int draws, boolean shifted,
                                   int start, int lift, int fill, int retire) {
        assertEquals(base, rise.baseHeight());
        assertEquals(draws, rise.playerDraws());
        assertEquals(shifted, rise.shifted());
        assertEquals(start, rise.start());
        assertEquals(lift, rise.lastLiftAt());
        assertEquals(fill, rise.fillAt());
        assertEquals(retire, rise.retireAt());
    }

    @Test
    void repeatedPlayerDrawsDoNotConsumeAdditionalPlatforms() {
        var sites = List.of(new BlockPos(0, 83, 0), new BlockPos(4, 83, 0), new BlockPos(8, 83, 0),
                new BlockPos(12, 83, 0), new BlockPos(16, 83, 0));
        var choices = new ArrayDeque<>(List.of(0, 0, 1, 1, 0));
        assertEquals(List.of(sites.get(1), sites.get(3), sites.get(2)), GuardianTerrain.chooseSites(sites,
                List.of(new Vec3d(0.5, 84, 0.5), new Vec3d(16.5, 84, 0.5)), 4, bound -> choices.remove()));
    }

    @Test
    void shiftedSiteGridUsesOppositeColumnsInEachRow() {
        var normal = GuardianTerrain.buildSites(83, false);
        var shifted = GuardianTerrain.buildSites(85, true);
        assertEquals(25, normal.size());
        assertEquals(25, shifted.size());
        assertEquals(List.of(new BlockPos(292, 83, 166), new BlockPos(300, 83, 166), new BlockPos(308, 83, 166),
                new BlockPos(296, 83, 162), new BlockPos(304, 83, 162)), normal.subList(0, 5));
        assertEquals(List.of(new BlockPos(296, 85, 166), new BlockPos(304, 85, 166), new BlockPos(292, 85, 162),
                new BlockPos(300, 85, 162), new BlockPos(308, 85, 162)), shifted.subList(0, 5));
    }

    @Test
    void liftsOnlyFromTheAlignedOneBlockRadius() {
        var sites = List.of(new BlockPos(300, 85, 152));
        assertTrue(GuardianTerrain.nearRisingLayer(new BlockPos(297, 85, 154), sites, 1));
        assertTrue(GuardianTerrain.nearRisingLayer(new BlockPos(302, 84, 154), sites, 1));
        assertFalse(GuardianTerrain.nearRisingLayer(new BlockPos(303, 85, 154), sites, 1));
        assertFalse(GuardianTerrain.nearRisingLayer(new BlockPos(302, 87, 154), sites, 1));
        assertFalse(GuardianTerrain.nearRisingLayer(new BlockPos(297, 86, 149), sites, 1));
        assertFalse(GuardianTerrain.nearRisingLayer(new BlockPos(297, 87, 154), sites, 1));
        assertTrue(GuardianTerrain.nearRisingLayer(new BlockPos(297, 87, 154), sites, 2));
    }
}
