package zb.pl.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static zb.pl.map.NuclearBombEncounter.Exposure.OUTSIDE;
import static zb.pl.map.NuclearBombEncounter.Exposure.SAFE;
import static zb.pl.map.NuclearBombEncounter.Exposure.STRUCK;

final class NuclearBombEncounterTest {
    @Test
    void shelterUsesDifferentInclusiveEntryAndExitDistances() {
        assertSame(OUTSIDE, OUTSIDE.atShelterDistance(Math.nextUp(9.0)));
        assertSame(SAFE, OUTSIDE.atShelterDistance(9.0));
        assertSame(SAFE, SAFE.atShelterDistance(12.25));
        assertSame(SAFE, SAFE.atShelterDistance(Math.nextDown(16.0)));
        assertSame(OUTSIDE, SAFE.atShelterDistance(16.0));
    }

    @Test
    void anAlreadyCountedCasualtyKeepsItsStateUntilTheEventEnds() {
        assertSame(STRUCK, STRUCK.atShelterDistance(0));
        assertSame(STRUCK, STRUCK.atShelterDistance(16));
    }
}
