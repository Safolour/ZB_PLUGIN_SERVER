package zb.pl.match;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MatchEligibilityTest {
    @Test
    void privilegedCommandAndAttributesDisqualifyOnlyTheScoredMatchSnapshot() {
        var eligibility = new MatchEligibility(false);
        assertFalse(eligibility.privilegedCommand(false));
        assertTrue(eligibility.eligible());
        assertTrue(eligibility.privilegedCommand(true));
        assertEquals(MatchEligibility.Reason.PRIVILEGED_COMMAND, eligibility.reason());
        assertEquals(MatchEligibility.Reason.PRIVILEGED_COMMAND, eligibility.announceOnce());
        assertNull(eligibility.announceOnce(), "the same match reason is not broadcast twice");
        eligibility.reset();
        eligibility.started(new MatchMultipliers(120, 100));
        assertEquals(MatchEligibility.Reason.ATTRIBUTES, eligibility.reason());
        assertFalse(eligibility.privilegedCommand(true), "the non-standard start-time reason has priority");
        assertEquals(MatchEligibility.Reason.ATTRIBUTES, eligibility.announceOnce());
        assertNull(eligibility.announceOnce());
        eligibility.reset();
        eligibility.started(MatchMultipliers.STANDARD);
        assertTrue(eligibility.eligible());
    }

    @Test
    void cheatMatchesRemainUnrankedRegardlessOfOtherEligibilityInputs() {
        var eligibility = new MatchEligibility(true);
        eligibility.started(MatchMultipliers.STANDARD);
        assertFalse(eligibility.privilegedCommand(true));
        eligibility.started(new MatchMultipliers(120, 80));
        assertEquals(MatchEligibility.Reason.CHEATS, eligibility.reason());
        assertEquals(MatchEligibility.Reason.CHEATS, eligibility.announceOnce());
        assertFalse(eligibility.eligible());
    }
}
