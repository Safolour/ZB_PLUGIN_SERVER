package zb.lib.stats;

import java.util.Locale;

public enum StatMetric {
    MATCHES, WINS, HIGHEST_ROUND, TOTAL_ROUNDS, FASTEST_WIN_MS, PLAY_TIME_MS,
    ZOMBIE_KILLS, REVIVES, KNOCKDOWNS, DEATHS, DOORS_OPENED, WINDOWS_REPAIRED,
    SHOTS, HITS, HEADSHOTS, HIT_RATE, HEADSHOT_RATE;

    String column() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String display(long value) {
        return switch (this) {
            case FASTEST_WIN_MS, PLAY_TIME_MS -> {
                long seconds = value / 1000;
                yield String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
            }
            case HIT_RATE, HEADSHOT_RATE -> String.format(Locale.ROOT, "%d.%02d%%", value / 100, value % 100);
            default -> Long.toString(value);
        };
    }
}
