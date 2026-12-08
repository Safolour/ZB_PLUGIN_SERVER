package zb.pl.map.firelord.escape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtString;
import org.junit.jupiter.api.Test;

final class TerminalInputTest {
    @Test
    void cellAndVanillaEscapeButtonRoundTrip() {
        for (int cell : new int[]{-1, 1, 15}) {
            var input = new TerminalInput("1z141z3", cell);
            var action = input.action();
            assertEquals(TerminalInput.ID, action.id());
            assertEquals(Optional.of(input), TerminalInput.decode(action.payload()));
        }
    }

    @Test
    void ignoresMalformedInputs() {
        assertTrue(TerminalInput.decode(Optional.empty()).isEmpty());
        assertTrue(TerminalInput.decode(Optional.of(NbtString.of("1"))).isEmpty());
        assertTrue(TerminalInput.decode(Optional.of(new NbtCompound())).isEmpty());
        for (int cell : new int[]{-2, 0, 16}) {
            assertTrue(TerminalInput.decode(new TerminalInput("1", cell).action().payload()).isEmpty());
        }
        assertTrue(TerminalInput.decode(new TerminalInput("12345678", 1).action().payload()).isEmpty());
        var wrongType = new NbtCompound();
        wrongType.putString("attempt", "1");
        wrongType.putFloat("cell", 1);
        assertTrue(TerminalInput.decode(Optional.of(wrongType)).isEmpty());
    }
}
