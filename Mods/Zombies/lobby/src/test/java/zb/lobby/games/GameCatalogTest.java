package zb.lobby.games;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GameCatalogTest {
    @Test
    void centersTheOnlyIntegratedMapInTheGamePicker() {
        assertEquals(3, GameSelectionPolicy.ROWS);
        assertEquals(13, GameSelectionPolicy.slotOf("lab"));
        for (String retired : new String[]{"cc", "dd", "ee"}) {
            assertEquals(-1, GameSelectionPolicy.slotOf(retired), retired);
        }
    }
}
