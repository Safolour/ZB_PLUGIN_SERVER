package zb.pl.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static zb.pl.player.RegenerationClock.Update.HEAL;
import static zb.pl.player.RegenerationClock.Update.IDLE;
import static zb.pl.player.RegenerationClock.Update.INDICATOR;

import org.junit.jupiter.api.Test;

class RegenerationClockTest {
    @Test
    void heatSuppressesTheNaturalHalfAndKeepsThePerk() {
        assertInterval(false, true, 25);
        assertInterval(true, true, 12);
        var clock = new RegenerationClock();
        for (int tick = 0; tick < 80; tick++) assertEquals(IDLE, clock.tick(false, false));
        assertEquals(INDICATOR, clock.tick(true, false));
    }

    @Test
    void acquiringThePerkClampsTheRemainingNaturalCooldown() {
        var clock = new RegenerationClock();
        assertEquals(INDICATOR, clock.tick(true, false));
        for (int tick = 0; tick < 11; tick++) assertEquals(INDICATOR, clock.tick(true, true));
        assertEquals(HEAL, clock.tick(true, true));
    }

    private static void assertInterval(boolean natural, boolean fast, int first) {
        var clock = new RegenerationClock();
        for (int repeat = 0; repeat < 3; repeat++) {
            for (int tick = 1; tick < first; tick++) assertEquals(INDICATOR, clock.tick(natural, fast));
            assertEquals(HEAL, clock.tick(natural, fast));
            assertEquals(IDLE, clock.tick(natural, fast));
        }
    }
}
