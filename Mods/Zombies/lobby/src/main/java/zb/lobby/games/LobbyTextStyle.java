package zb.lobby.games;

import net.minecraft.text.Text;

/** Applies the non-italic style used by the original lobby's container labels. */
final class LobbyTextStyle {
    private LobbyTextStyle() {}

    static Text upright(Text text) {
        return text.copy().styled(style -> style.withItalic(false));
    }
}
