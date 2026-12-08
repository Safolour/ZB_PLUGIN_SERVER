package zb.pl.mob;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CreationPickaxesTest {
    @Test
    void chargeUsesTheTruncatedHealthPercentageAndKeepsProgressBetweenHits() {
        assertEquals(76, CreationPickaxes.charge(75, 1_135, 1_600));
        assertEquals(75, CreationPickaxes.charge(75, 1_136, 1_600));
        assertEquals(1, CreationPickaxes.charge(0, 2_129, 3_000));
        assertEquals(0, CreationPickaxes.charge(0, 2_130, 3_000));
    }

    @Test
    void aChargedWielderStaysReadyWhileWaitingForItsNavigationTarget() {
        assertEquals(150, CreationPickaxes.charge(149, 1_120, 1_600));
        assertEquals(150, CreationPickaxes.charge(150, 1_120, 1_600));
        assertEquals(150, CreationPickaxes.charge(150, 1_600, 1_600));
    }
}
