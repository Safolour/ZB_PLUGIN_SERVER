package zb.lobby.scoreboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import org.junit.jupiter.api.Test;

class ScoreboardModuleTest {
    @Test
    void sidebarContainsOnlyTheSixRequestedRows() {
        ZonedDateTime now = ZonedDateTime.parse("2026-11-29T15:04:05+08:00[Asia/Shanghai]");
        List<Text> rows = Arrays.stream(ScoreboardModule.Row.values()).map(row -> row.render(now, 7)).toList();

        assertEquals(6, rows.size());
        assertEquals(Text.literal("26/11/29").formatted(Formatting.GRAY), rows.get(0));
        assertEquals(Text.empty(), rows.get(1));
        assertLabelAndValue(rows.get(2), "zb.mainlobby.scoreboard.1", "7");
        assertLabelAndValue(rows.get(3), "zb.mainlobby.scoreboard.3", "15:04:05");
        assertEquals(Text.empty(), rows.get(4));
        assertEquals(Text.translatable("zb.mainlobby.scoreboard.4"), rows.get(5));
    }

    private static void assertLabelAndValue(Text line, String key, String value) {
        assertEquals(key, ((TranslatableTextContent) line.getContent()).getKey());
        assertEquals(List.of(Text.literal(value).formatted(Formatting.GREEN)), line.getSiblings());
    }
}
