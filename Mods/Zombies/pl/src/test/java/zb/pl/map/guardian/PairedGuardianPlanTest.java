package zb.pl.map.guardian;

import org.junit.jupiter.api.Test;
import zb.pl.map.guardian.GuardianFighter.Move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PairedGuardianPlanTest {
    @Test
    void firstPairWaitsForBothTravelersThenStartsTheSharedSummon() {
        var plan = new PairedGuardianPlan(2);
        assertEquals(new PairedGuardianPlan.Beat(Move.TRAVEL, Move.TRAVEL, 0, false, false), startAfterSurfacing(plan));
        for (int i = 0; i < 90; i++) assertNull(plan.tick(true, false, true));
        assertFalse(plan.readyToSink());
        for (int i = 1; i < 20; i++) assertNull(plan.tick(false, false, true));
        assertEquals(new PairedGuardianPlan.Beat(Move.SUSPENSE, Move.LABYRINTH, 80, true, true), plan.tick(false, false, true));
    }

    @Test
    void replacingSuspenseWithMissilesKeepsItsPartnerAndChangesTheCooldown() {
        var plan = new PairedGuardianPlan(2);
        startAfterSurfacing(plan);
        for (int i = 1; i < 20; i++) assertNull(plan.tick(false, false, false));
        assertEquals(new PairedGuardianPlan.Beat(Move.MISSILE, Move.LABYRINTH, 120, true, true), plan.tick(false, false, false));
        for (int i = 1; i < 120; i++) assertNull(plan.tick(false, false, false));
        assertEquals(Move.TRAVEL, plan.tick(false, false, false).warped());
    }

    @Test
    void twoShieldsFinishTheOngoingComboAndThenSink() {
        var plan = new PairedGuardianPlan(3);
        startAfterSurfacing(plan);
        for (int i = 1; i < 20; i++) plan.tick(false, false, true);
        assertEquals(new PairedGuardianPlan.Beat(Move.SHOCKWAVE, Move.ATTRACT, 200, false, true), plan.tick(false, false, true));
        for (int i = 1; i < 200; i++) {
            assertNull(plan.tick(false, true, true));
            assertFalse(plan.readyToSink());
        }
        assertNull(plan.tick(false, true, true));
        assertTrue(plan.readyToSink());
    }

    private static PairedGuardianPlan.Beat startAfterSurfacing(PairedGuardianPlan plan) {
        for (int tick = 0; tick < 20; tick++) {
            assertNull(plan.tick(false, false, true));
            assertFalse(plan.readyToSink());
        }
        return plan.tick(false, false, true);
    }
}
