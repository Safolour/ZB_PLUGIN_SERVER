package zb.pl.presentation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FloatingHealthTest {
    @Test void titanAndEclipseKeepExactBoundariesAndRoundOtherValuesUp() {
        var fill = FloatingHealth.Fill.CEILING;
        assertEquals(120, fill.segments(74870, 75000, 120));
        assertEquals(60, fill.segments(37500, 75000, 120));
        assertEquals(60, fill.segments(37499, 75000, 120));
        assertEquals(120, fill.segments(5968, 6000, 120));
        assertEquals(119, fill.segments(5950, 6000, 120));
    }

    @Test void originSelectsTheReferenceThresholdOnEachSideOfTheTransition() {
        assertEquals(15, FloatingHealth.Fill.STRICT_THRESHOLD.segments(89880, 90000, 15));
        assertEquals(8, FloatingHealth.Fill.STRICT_THRESHOLD.segments(45000, 90000, 15));
        assertEquals(7, FloatingHealth.Fill.FLOOR.segments(45000, 90000, 15));
        assertEquals(8, FloatingHealth.Fill.FLOOR.segments(48200, 90000, 15));
    }
}
