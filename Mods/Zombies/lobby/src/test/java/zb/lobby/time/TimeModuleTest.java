package zb.lobby.time;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import zb.lobby.spawn.Season;

class TimeModuleTest {
    @Test
    void monthChangesAccordingToTheConfiguredTimeZone() {
        Instant midnightInShanghai = Instant.parse("2026-11-30T16:00:00Z");
        ZoneId shanghai = ZoneId.of("Asia/Shanghai");
        TimeModule before = new TimeModule(Clock.fixed(midnightInShanghai.minusSeconds(1), shanghai));
        TimeModule after = new TimeModule(Clock.fixed(midnightInShanghai, shanghai));

        assertEquals(Season.AUTUMN, Season.fromMonth(before.now().getMonth()));
        ZonedDateTime now = after.now();
        assertEquals(ZonedDateTime.parse("2026-12-01T00:00:00+08:00[Asia/Shanghai]"), now);
        assertEquals(Season.WINTER, Season.fromMonth(now.getMonth()));
    }
}
