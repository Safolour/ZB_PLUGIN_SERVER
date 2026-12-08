package zb.pl.map.firelord.escape;

import java.util.Optional;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtInt;
import net.minecraft.nbt.NbtString;
import net.minecraft.text.ClickEvent;
import net.minecraft.util.Identifier;

/** Wire format shared by vanilla dialog buttons and the server's terminal handler. */
public record TerminalInput(String attempt, int cell) {
    public static final Identifier ID = Identifier.of("zb_pl", "terminal");

    ClickEvent.Custom action() {
        var data = new NbtCompound();
        data.putString("attempt", attempt);
        data.putInt("cell", cell);
        return new ClickEvent.Custom(ID, Optional.of(data));
    }

    public static Optional<TerminalInput> decode(Optional<NbtElement> payload) {
        if (!(payload.orElse(null) instanceof NbtCompound data)
                || !(data.get("attempt") instanceof NbtString attempt)
                || !(data.get("cell") instanceof NbtInt cell)) return Optional.empty();
        String token = attempt.value();
        int button = cell.value();
        if (token.isEmpty() || token.length() > 7 || button == 0 || button < -1 || button > 15) return Optional.empty();
        return Optional.of(new TerminalInput(token, button));
    }
}
