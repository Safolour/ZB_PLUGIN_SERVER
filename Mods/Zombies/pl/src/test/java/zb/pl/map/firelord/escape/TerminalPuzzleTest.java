package zb.pl.map.firelord.escape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.util.Formatting;
import org.junit.jupiter.api.Test;

class TerminalPuzzleTest {
    @Test
    void onlyFourAuthoredModesCanBeAssignedInPlay() {
        assertEquals(TerminalPuzzle.Mode.COLORS, TerminalPuzzle.pickMode(limit -> {
            assertEquals(4, limit);
            return 0;
        }));
        assertEquals(TerminalPuzzle.Mode.COPPER, TerminalPuzzle.pickMode(limit -> 1));
        assertEquals(TerminalPuzzle.Mode.ORDER, TerminalPuzzle.pickMode(limit -> 2));
        assertEquals(TerminalPuzzle.Mode.PANES, TerminalPuzzle.pickMode(limit -> limit - 1));
    }

    @Test
    void uniformColorDrawStartsUnsolvedAndThenCyclesThroughFiveColors() {
        var puzzle = new TerminalPuzzle(TerminalPuzzle.Mode.COLORS, limit -> 0);
        assertEquals(Formatting.GOLD, puzzle.color(0));
        assertEquals(Formatting.RED, puzzle.color(1));
        assertFalse(puzzle.click(0));
        assertEquals(Formatting.YELLOW, puzzle.color(0));
        assertFalse(puzzle.click(0));
        assertEquals(Formatting.GREEN, puzzle.color(0));
        assertFalse(puzzle.click(0));
        assertEquals(Formatting.BLUE, puzzle.color(0));
        assertTrue(puzzle.click(0));
    }

    @Test
    void lampsToggleOnlyTheSelectedCellAndOrthogonalNeighbors() {
        for (var mode : List.of(TerminalPuzzle.Mode.COPPER, TerminalPuzzle.Mode.REDSTONE)) {
            var puzzle = new TerminalPuzzle(mode, limit -> 4);
            String active = mode == TerminalPuzzle.Mode.COPPER ? "\uF000" : "\uF001";
            String inactive = mode == TerminalPuzzle.Mode.COPPER ? "\uF001" : "\uF000";
            for (int cell = 0; cell < 9; cell++) {
                boolean cross = List.of(1, 3, 4, 5, 7).contains(cell);
                assertEquals(cross ? active : inactive, puzzle.glyph(cell));
            }
            assertTrue(puzzle.click(4));
        }
    }

    @Test
    void orderAndPanesKeepTheirOwnClickAndFeedbackRules() {
        var order = new TerminalPuzzle(TerminalPuzzle.Mode.ORDER, limit -> limit - 1);
        assertEquals("\uF010", order.glyph(9));
        assertEquals(Formatting.YELLOW, order.color(0));
        assertFalse(order.click(1));
        assertEquals(Formatting.RED, order.color(1));
        assertFalse(order.click(0));
        assertEquals(Formatting.GREEN, order.color(0));
        assertEquals(Formatting.YELLOW, order.color(1));
        for (int cell = 1; cell < 11; cell++) assertFalse(order.click(cell));
        assertTrue(order.click(11));

        var panes = new TerminalPuzzle(TerminalPuzzle.Mode.PANES, limit -> 1);
        assertEquals("\uF000", panes.glyph(0));
        assertEquals("\uF003", panes.glyph(14));
        assertFalse(panes.click(14));
        assertTrue(panes.click(0));
        assertTrue(panes.accepts(15));
        assertFalse(panes.accepts(16));
    }

    @Test
    void publishedGridSizesMatchTheAuthoredModes() {
        assertEquals(List.of(9, 9, 12, 15, 9), java.util.Arrays.stream(TerminalPuzzle.Mode.values())
                .map(mode -> mode.cells).toList());
        assertEquals(List.of(3, 3, 4, 3, 3), java.util.Arrays.stream(TerminalPuzzle.Mode.values())
                .map(mode -> mode.columns).toList());
        var puzzle = new TerminalPuzzle(TerminalPuzzle.Mode.COPPER, limit -> 0);
        assertFalse(puzzle.accepts(0));
        assertFalse(puzzle.click(-1));
        assertFalse(puzzle.click(9));
        assertTrue(puzzle.click(4));
    }
}
