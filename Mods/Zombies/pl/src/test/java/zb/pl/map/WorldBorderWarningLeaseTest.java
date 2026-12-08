package zb.pl.map;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class WorldBorderWarningLeaseTest {
    @Test
    void restoresNonzeroConfiguredWarningDistance() {
        assertLeaseRestores(5);
    }

    @Test
    void restoresZeroConfiguredWarningDistance() {
        assertLeaseRestores(0);
    }

    @Test
    void repeatedRestoreIsIdempotentAndNextLeaseCapturesTheNewOriginal() {
        var value = new AtomicInteger(5);
        var lease = new WorldBorderWarningLease(value::get, value::set);
        lease.acquire(1_000_000_000);
        lease.restore();
        lease.restore();
        assertEquals(5, value.get());

        value.set(12);
        lease.acquire(1_000_000_000);
        lease.restore();
        assertEquals(12, value.get());
    }

    private static void assertLeaseRestores(int original) {
        var value = new AtomicInteger(original);
        var lease = new WorldBorderWarningLease(value::get, value::set);
        lease.acquire(1_000_000_000);
        assertEquals(1_000_000_000, value.get());
        lease.acquire(1_500_000_000);
        assertEquals(1_500_000_000, value.get());
        lease.restore();
        assertEquals(original, value.get());
    }
}
