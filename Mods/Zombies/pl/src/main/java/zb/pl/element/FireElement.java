package zb.pl.element;

import java.util.Locale;

/** The four fire elements used by the authored Lab reactions. */
public enum FireElement {
    ASHES(0x2f4f4f), CRIMSON(0xdc143c), SPIRIT(0xd9fcff), WARPED(0x008b8b);

    private final int color;

    FireElement(int color) { this.color = color; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public int color() { return color; }
}
