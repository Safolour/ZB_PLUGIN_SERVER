package zb.pl.map.origin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class OriginGeometryTest {
    @Test
    void rejectsSupportedCellsAtFiveBlocksAndKeepsTheTrueThreeDimensionalDistance() {
        var first = new Vec3d(288.5, 92, 130.5);
        var second = new Vec3d(288.5, 92, 134.5);
        var exactEdge = new Vec3d(291.5, 96, 130.5);
        var choices = List.of(first, second);
        assertEquals(Optional.of(second), OriginGeometry.chooseDestination(false, List.of(exactEdge), choices::contains, count -> {
            assertEquals(1, count);
            return 0;
        }));
        assertEquals(Optional.of(first), OriginGeometry.chooseDestination(false, List.of(exactEdge.add(0, 0.01, 0)), choices::contains, count -> {
            assertEquals(2, count);
            return 0;
        }));
    }

    @Test
    void originMayUseTheAlternateButMustWaitIfItTooIsOccupied() {
        var alternate = new Vec3d(304.5, 92, 154.5);
        assertEquals(Optional.of(alternate), OriginGeometry.chooseDestination(false, List.of(), at -> false, count -> {
            throw new AssertionError("Empty grid must not be drawn from");
        }));
        assertTrue(OriginGeometry.chooseDestination(false, List.of(alternate.add(0, 0, 5)), at -> false, count -> 0).isEmpty());
    }

    @Test
    void titanUsesOnlyAnUnoccupiedEastGridCellAndHasNoAlternate() {
        var first = new Vec3d(342.5, 92, 135.5);
        var second = new Vec3d(342.5, 92, 139.5);
        assertEquals(Optional.of(second), OriginGeometry.chooseDestination(true, List.of(first.add(0, 0, -1.1)),
                List.of(first, second)::contains, count -> count - 1));
        assertTrue(OriginGeometry.chooseDestination(true, List.of(first, second), List.of(first, second)::contains, count -> 0).isEmpty());
        assertTrue(OriginGeometry.chooseDestination(true, List.of(), at -> false, count -> 0).isEmpty());
    }
}
