package zb.pl.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import org.junit.jupiter.api.Test;

class MatchSidebarTest {
    @Test
    void keepsScoreboardBalanceGoldOutsideTheWhiteSeparator() {
        var balance = Text.literal("1,234").formatted(Formatting.GOLD);
        var line = MatchSidebar.participantLine("Safolour", balance);

        assertEquals(0xffffff, line.getStyle().getColor().getRgb());
        assertEquals(0xffffff, line.getSiblings().get(0).getStyle().getColor().getRgb());
        assertEquals("zb.game.scoreboard.player.separator",
                ((TranslatableTextContent) line.getSiblings().get(0).getContent()).getKey());
        assertEquals(0xffaa00, line.getSiblings().get(1).getStyle().getColor().getRgb());
        assertEquals("1,234", line.getSiblings().get(1).getString());
    }
}
