package zb.pl.mob.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LamdaLaserTest {
    @Test
    void fireworkArcStopsAt350DegreesAsInTheOriginalCounter() {
        var arc = LamdaLaser.ringDirections(0, 0);
        assertEquals(35, arc.size());
        assertEquals(-0.1736, arc.getFirst().x, 0.0002);
        assertEquals(0.1736, arc.getLast().x, 0.0002);
        assertEquals(0.9848, arc.getLast().z, 0.0002);
    }
}
