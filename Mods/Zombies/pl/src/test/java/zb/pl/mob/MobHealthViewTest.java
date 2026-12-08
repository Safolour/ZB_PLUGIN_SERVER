package zb.pl.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class MobHealthViewTest {
    @Test void authoredHealthAboveVanillaLimitRemainsUnscaled() {
        assertEquals(1_025, MobHealthView.maximum(10_250));
        assertEquals(10_000, MobHealthView.maximum(100_000));
        assertEquals(5_000, MobHealthView.current(50_000, 100_000));
        assertEquals(2_137.1f, MobHealthView.current(21_371, 30_000));
        assertEquals(0.1f, MobHealthView.current(0, 30_000));
    }
}
