package zb.lobby.games;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.text.Text;
import org.junit.jupiter.api.Test;

class LobbyTextStyleTest {
    @Test
    void menuLabelExplicitlyOverridesMinecraftItalicDefault() {
        Text source = Text.translatable("zb.lobby.games.create_room");
        Text rendered = LobbyTextStyle.upright(source);

        assertEquals(false, rendered.getStyle().isItalic());
        assertEquals(source.getContent(), rendered.getContent());
    }
}
