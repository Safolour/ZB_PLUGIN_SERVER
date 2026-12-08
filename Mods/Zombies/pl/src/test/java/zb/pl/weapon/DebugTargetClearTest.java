package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DebugTargetClearTest {
    @Test
    void dispatchUsesSnapshotWhenDeathCallbacksUnregisterTargets() {
        var tracked = new ArrayList<>(List.of("first", "skip", "second"));
        var cleared = new ArrayList<String>();

        int count = DebugTargetClear.dispatch(tracked, target -> !target.equals("skip"), target -> {
            cleared.add(target);
            tracked.remove(target);
        });

        assertEquals(2, count);
        assertEquals(List.of("first", "second"), cleared);
        assertEquals(List.of("skip"), tracked);
    }
}
