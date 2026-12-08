package zb.pl.map.firelord.escape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.junit.jupiter.api.Test;

final class EscapeTerrainTest {
    @Test
    void collapseTriggerUsesTheCenteredMarkerAndPlayerBounds() {
        var trigger = EscapeTerrain.collapseTrigger(new BlockPos(337, 89, 212));
        assertEquals(new Box(337.5, 90, 212.5, 339.5, 91, 214.5), trigger);
        assertFalse(trigger.intersects(new Box(336.9, 90, 213, 337.5, 91.8, 213.6)));
        assertTrue(trigger.intersects(new Box(339.4, 90, 214.4, 340, 91.8, 215)));
        assertFalse(trigger.intersects(new Box(338, 91, 213, 338.6, 92.8, 213.6)));
    }

    @Test
    void fanChecksTheSameInclusiveThousandthsForAllFourHeights() {
        for (var fan : EscapeTerrain.FANS) {
            double base = fan.source().y;
            var body = fan.volume();
            assertFalse(fan.lifts(base - 0.051, body));
            assertTrue(fan.lifts(base - 0.05, body));
            assertTrue(fan.lifts(base + 0.7509, body));
            assertFalse(fan.lifts(base + 0.751, body));
        }
    }

    @Test
    void fanCanLiftAPlayerWhoseBodyButNotCenterEntersItsFootprint() {
        var fan = EscapeTerrain.FANS.getFirst();
        assertTrue(fan.lifts(88.1, new Box(329.9, 88.1, 190.1, 330.5, 89.9, 190.7)));
        assertFalse(fan.lifts(88.1, new Box(330, 88.1, 190.1, 330.6, 89.9, 190.7)));
    }
}
