package zb.pl.map.firelord.escape;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class EscapeRoomsTest {
    @Test
    void anOpenFirstTransitExitMergesRoomsForOneLivingAdventurer() {
        var open = Set.of("1a");
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB, List.of(EscapeRooms.Room.FIRST_EAST), open::contains));
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.FIRST_EAST, List.of(EscapeRooms.Room.FIRST_HUB), open::contains));
        assertTrue(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB, List.of(EscapeRooms.Room.FIRST_EAST), ignored -> false));
    }

    @Test
    void everyTransitExitUsesItsOwnOpenGate() {
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB, List.of(EscapeRooms.Room.FIRST_SOUTH), Set.of("1b")::contains));
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.SECOND_HUB, List.of(EscapeRooms.Room.OUTER_EAST), Set.of("4a")::contains));
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.SECOND_HUB, List.of(EscapeRooms.Room.OUTER_SOUTH), Set.of("4b")::contains));
        assertTrue(EscapeRooms.fast(EscapeRooms.Room.SECOND_HUB, List.of(EscapeRooms.Room.OUTER_EAST), Set.of("4b")::contains));
    }

    @Test
    void transitMergeDoesNotApplyWithMultipleLivingAdventurers() {
        var open = Set.of("1a");
        assertTrue(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB,
                List.of(EscapeRooms.Room.FIRST_EAST, EscapeRooms.Room.SECOND_EAST), open::contains));
    }

    @Test
    void unrelatedRoomsAndAnEmptyRoomKeepExistingAcceleration() {
        assertTrue(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB, List.of(EscapeRooms.Room.SECOND_EAST), ignored -> true));
        assertTrue(EscapeRooms.fast(EscapeRooms.Room.FIRST_HUB, List.of(), ignored -> true));
        assertFalse(EscapeRooms.fast(EscapeRooms.Room.OUTSIDE, List.of(), ignored -> true));
    }
}
