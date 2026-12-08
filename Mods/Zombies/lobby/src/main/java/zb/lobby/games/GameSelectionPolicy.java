package zb.lobby.games;

import java.util.Map;

/** Layout of the currently integrated maps; historical maps still have profile tiles. */
final class GameSelectionPolicy {
    static final int ROWS = 3;
    private static final int COLUMNS = 9;
    private static final Map<String, Integer> SLOTS = Map.of("lab", ROWS * COLUMNS / 2);

    private GameSelectionPolicy() {}

    static int slotOf(String gameId) { return SLOTS.getOrDefault(gameId, -1); }
}
