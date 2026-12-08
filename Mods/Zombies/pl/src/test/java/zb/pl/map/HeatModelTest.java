package zb.pl.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import zb.pl.map.temperature.HeatModel;

class HeatModelTest {
    @Test
    void accumulatesFractionalHeatAndResetsOutsideTheNetherRounds() {
        var heat = new HeatModel();
        heat.round(21);
        for (int tick = 0; tick < 440; tick++) heat.tick(2, 1, 0);
        assertEquals(1, heat.temperature());
        heat.round(22);
        assertEquals(1, heat.temperature());
        heat.round(41);
        assertFalse(heat.showsTemperature());
        assertEquals(0, heat.temperature());
    }

    @Test
    void firelordAndChaseHaveDifferentRiseIntervals() {
        var heat = new HeatModel();
        heat.round(40);
        for (int tick = 0; tick < 41 * 300; tick++) heat.tick(900, 900, 900);
        assertEquals(41, heat.temperature());
        assertEquals(70, heat.gunPercent());
        assertFalse(heat.naturalHealing());
        heat.chase(true);
        for (int tick = 0; tick < 12; tick++) heat.tick(0, 0, 0);
        assertEquals(42, heat.temperature());
        heat.purify(24);
        assertEquals(18, heat.temperature());
        assertTrue(heat.naturalHealing());
    }
}
