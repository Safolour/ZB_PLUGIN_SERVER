package zb.pl.map;

import java.util.function.IntSupplier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LabLavaTest {
    private static final IntSupplier NO_DRAW = () -> { throw new AssertionError("early lava hit should use the fixed table"); };

    @Test
    void bounceAndDamageUseIndependentThreeAndTenTickWindows() {
        var clock = new LabLava.ContactClock();
        assertEquals(new LabLava.Contact(true, 30), clock.contact(1, NO_DRAW));
        assertEquals(new LabLava.Contact(false, 0), clock.contact(3, NO_DRAW));
        assertEquals(new LabLava.Contact(true, 0), clock.contact(4, NO_DRAW));
        assertEquals(new LabLava.Contact(true, 0), clock.contact(7, NO_DRAW));
        assertEquals(new LabLava.Contact(true, 0), clock.contact(10, NO_DRAW));
        assertEquals(new LabLava.Contact(false, 30), clock.contact(11, NO_DRAW));
    }

    @Test
    void damageEscalatesAndResetsOnTheHundredthDryTick() {
        var clock = new LabLava.ContactClock();
        int[] table = {30, 30, 60, 90, 150};
        for (int i = 0; i < table.length; i++) assertEquals(table[i], clock.contact(10L * i, NO_DRAW).damageTenths());
        assertEquals(100, clock.contact(50, () -> 10).damageTenths());
        assertEquals(200, clock.contact(60, () -> 20).damageTenths());
        assertTrue(clock.recent(159));
        assertFalse(clock.recent(160));
        assertEquals(30, clock.contact(160, NO_DRAW).damageTenths());
        assertTrue(clock.recent(160));
    }

    @Test
    void pendingBounceIsNotAHitAndDoesNotExtendTheScorchedWindow() {
        var clock = new LabLava.ContactClock();
        clock.contact(12_000, NO_DRAW);
        assertEquals(new LabLava.Contact(true, 0), clock.contact(12_007, NO_DRAW));
        assertTrue(clock.recent(12_099));
        assertFalse(clock.recent(12_100));
    }
}
