package zb.pl.map.firelord.escape;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.util.Formatting;

/** The original five terminal puzzle types, with each attempt isolated to one player. */
final class TerminalPuzzle {
    /** The old terminal spawn selects 0..3. The fifth dialog is defined but not drawn. */
    private static final List<Mode> LIVE_MODES = List.of(Mode.COLORS, Mode.COPPER, Mode.ORDER, Mode.PANES);
    private static final Formatting[] COLORS = {Formatting.RED, Formatting.GOLD, Formatting.YELLOW, Formatting.GREEN, Formatting.BLUE};
    private static final List<String> ORDER_GLYPHS = List.of("\uF001", "\uF002", "\uF003", "\uF004", "\uF005", "\uF006",
            "\uF007", "\uF008", "\uF009", "\uF010", "\uF011", "\uF012");

    enum Mode {
        COLORS(9, 3, "colors"), COPPER(9, 3, "copperlight"), ORDER(12, 4, "order"),
        PANES(15, 3, "colors"), REDSTONE(9, 3, "redstonelamp");

        final int cells, columns;
        final String font;

        Mode(int cells, int columns, String font) {
            this.cells = cells;
            this.columns = columns;
            this.font = font;
        }
    }

    static Mode pickMode(IntUnaryOperator choose) { return LIVE_MODES.get(choose.applyAsInt(LIVE_MODES.size())); }

    private final Mode mode;
    private final int[] values;
    private int step = 1;

    TerminalPuzzle(Mode mode, IntUnaryOperator choose) {
        this.mode = mode;
        values = new int[mode.cells];
        switch (mode) {
            case COLORS -> {
                Arrays.setAll(values, ignored -> choose.applyAsInt(5));
                if (solved()) values[0] = (values[0] + 1) % 5;
            }
            case COPPER, REDSTONE -> {
                Arrays.fill(values, mode == Mode.COPPER ? 1 : 0);
                for (int index = 0; index < 8; index++) toggle(choose.applyAsInt(9));
                if (solved()) toggle(4);
            }
            case ORDER -> {
                Arrays.setAll(values, index -> index + 1);
                for (int index = values.length - 1; index > 0; index--) {
                    int other = choose.applyAsInt(index + 1);
                    int displaced = values[index];
                    values[index] = values[other];
                    values[other] = displaced;
                }
            }
            case PANES -> {
                Arrays.setAll(values, ignored -> choose.applyAsInt(2));
                if (solved()) values[0] = 0;
            }
        }
    }

    Mode mode() { return mode; }

    boolean accepts(int button) { return button >= 1 && button <= values.length; }

    boolean click(int cell) {
        if (cell < 0 || cell >= values.length) return false;
        switch (mode) {
            case COLORS -> values[cell] = (values[cell] + 1) % 5;
            case COPPER, REDSTONE -> toggle(cell);
            case ORDER -> { if (values[cell] == step) step++; }
            case PANES -> values[cell] = 1;
        }
        return solved();
    }

    String glyph(int cell) {
        if (mode == Mode.ORDER) return ORDER_GLYPHS.get(values[cell] - 1);
        if (mode == Mode.PANES) return values[cell] == 0 ? "\uF000" : "\uF003";
        return Character.toString(0xF000 + values[cell]);
    }

    Formatting color(int cell) {
        if (mode == Mode.COLORS) return COLORS[values[cell]];
        if (mode == Mode.ORDER) {
            if (values[cell] < step) return Formatting.GREEN;
            return values[cell] == step ? Formatting.YELLOW : Formatting.RED;
        }
        return null;
    }

    private boolean solved() {
        if (mode == Mode.ORDER) return step > values.length;
        int goal = switch (mode) {
            case COLORS -> values[0];
            case COPPER, PANES -> 1;
            case REDSTONE -> 0;
            case ORDER -> throw new IllegalStateException();
        };
        return Arrays.stream(values).allMatch(value -> value == goal);
    }

    private void toggle(int index) {
        values[index] ^= 1;
        if (index >= 3) values[index - 3] ^= 1;
        if (index + 3 < values.length) values[index + 3] ^= 1;
        if (index % 3 > 0) values[index - 1] ^= 1;
        if (index % 3 < 2) values[index + 1] ^= 1;
    }
}
