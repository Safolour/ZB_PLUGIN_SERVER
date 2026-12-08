package zb.lobby.time;

import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;

public final class TimeModule {
    public static final String ZONE_PROPERTY = "zb.lobby.time-zone";
    private final Clock clock;

    public TimeModule(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public static TimeModule fromServerSettings() {
        ZoneId zone = ZoneId.of(System.getProperty(ZONE_PROPERTY, "Asia/Shanghai"));
        return new TimeModule(Clock.system(zone));
    }

    public ZonedDateTime now() {
        return ZonedDateTime.now(clock);
    }
}
