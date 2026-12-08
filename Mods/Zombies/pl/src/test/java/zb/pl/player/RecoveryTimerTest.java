package zb.pl.player;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecoveryTimerTest {
    @Test
    void interruptedRescueRestartsTheOriginalDeathTimer() {
        var timer = new RecoveryTimer();
        var rescuer = UUID.randomUUID();
        for (int index = 0; index < 99; index++) timer.tick();
        timer.start(rescuer, true, 0);
        for (int index = 0; index < 9; index++) assertEquals(RecoveryTimer.Update.CONTINUING, timer.tick());
        timer.cancel();
        assertNull(timer.rescuer());
        assertEquals(500, timer.ticks());
        assertEquals(RecoveryTimer.Update.CONTINUING, timer.tick());
        assertEquals("24.9", timer.seconds());
        for (int index = 0; index < 499; index++) assertEquals(RecoveryTimer.Update.CONTINUING, timer.tick());
        assertEquals(RecoveryTimer.Update.DEAD, timer.tick());
    }

    @Test
    void rescueSpeedUsesTheDownedPlayersCooldownAtTheStart() {
        assertRescueTime(false, 0, 30, "1.4");
        assertRescueTime(true, 0, 10, "0.4");
        assertRescueTime(true, 1, 30, "1.4");
        assertRescueTime(true, RecoveryTimer.REVIVE_COOLDOWN_TICKS, 30, "1.4");
    }

    private static void assertRescueTime(boolean fastRevive, int cooldown, int ticks, String firstShown) {
        var timer = new RecoveryTimer();
        timer.start(UUID.randomUUID(), fastRevive, cooldown);
        assertEquals(ticks, timer.ticks());
        assertEquals(RecoveryTimer.Update.CONTINUING, timer.tick());
        assertEquals(firstShown, timer.seconds());
        for (int index = 1; index < ticks; index++) assertEquals(RecoveryTimer.Update.CONTINUING, timer.tick());
        assertEquals("0.0", timer.seconds());
        assertEquals(RecoveryTimer.Update.RESCUED, timer.tick());
    }
}
