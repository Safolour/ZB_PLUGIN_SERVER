package zb.pl.map.firelord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class FirelordVitalsTest {
    @Test
    void debugClearForcesDefeatEvenDuringAHealthLockedShieldPhase() {
        var fighter = new FirelordVitals();
        assertTrue(fighter.damage(100_000));
        assertTrue(fighter.beginShield(false));
        assertEquals(FirelordVitals.Phase.NEUTRALIZATION, fighter.phase());

        fighter.debugDefeat();

        assertEquals(FirelordVitals.Phase.DEFEATED, fighter.phase());
        assertEquals(0, fighter.health());
    }
    @Test
    void lethalHitsCannotSkipShieldsAndBusyCastsDeferPhaseChanges() {
        var fighter = new FirelordVitals();
        assertEquals(50_000, fighter.health());
        assertTrue(fighter.damage(100_000));
        assertEquals(33_333, fighter.health());
        assertFalse(fighter.beginShield(true));
        assertEquals(FirelordVitals.Phase.ASSAULT, fighter.phase());
        assertTrue(fighter.beginShield(false));
        assertFalse(fighter.damage(500));
        assertEquals(33_333, fighter.health());
        fighter.disarmShield();
        assertEquals(FirelordVitals.Phase.ECLIPSE, fighter.phase());
        assertTrue(fighter.damage(100_000));
        assertEquals(16_666, fighter.health());
        assertFalse(fighter.beginShield(true));
        assertTrue(fighter.beginShield(false));
        assertEquals(FirelordVitals.Phase.LEGION, fighter.phase());
        assertFalse(fighter.damage(500));
        fighter.disarmShield();
        assertEquals(FirelordVitals.Phase.ESCAPE, fighter.phase());
        assertFalse(fighter.damage(Integer.MAX_VALUE));
        assertEquals(16_666, fighter.health());
        fighter.escapeEnded();
        assertEquals(0, fighter.health());
    }
}
