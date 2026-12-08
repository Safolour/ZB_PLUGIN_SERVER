package zb.lobby.scoreboard;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.lib.stats.StatMetric;

/** Numbered keys, colors and ordering from the original chat selector and floating ranks. */
record LeaderboardSelection(RankMap map, Mode mode, Type type) {
    private static final String KEY = "zb.mainlobby.leaderboard.";
    private static final String DIALOGUE = "dialogue.";
    private static final List<Type> TYPES = List.of(Type.FASTEST, Type.WINS, Type.TOTAL, Type.BEST,
            Type.ACCURACY, Type.HEADSHOT_RATE, Type.KNOCKDOWNS, Type.REVIVES, Type.KILLS, Type.DEATHS,
            Type.DOORS, Type.WINDOWS);

    static MutableText text(String suffix, Object... args) {
        String key = KEY + suffix;
        return Text.translatableWithFallback(key, key, args);
    }

    List<Text> menu(String token) {
        Text[] maps = Arrays.stream(RankMap.values()).map(candidate ->
                option("3." + candidate.optionKey, token, "map_" + candidate.gameId,
                        candidate == map ? candidate.color : Formatting.GRAY)).toArray(Text[]::new);
        Text[] modes = map.modes.stream().map(candidate ->
                option("4." + candidate.optionKey, token, "mode_" + candidate.optionKey,
                        candidate.equals(mode) ? map.modeColor : Formatting.GRAY)).toArray(Text[]::new);
        Text[] metrics = TYPES.stream().map(candidate ->
                option("5." + candidate.key, token, "type_" + candidate.key,
                        candidate == type ? Formatting.AQUA : Formatting.GRAY)).toArray(Text[]::new);
        Text modeOptions = switch (map) {
            case CURSED -> dialogue("2.1", (Object[]) modes);
            case DARK -> dialogue("2.2", (Object[]) modes);
            case LAB -> dialogue("2.10");
        };
        return List.of(dialogue("0"), dialogue("1"), dialogue("3", dialogue("2.0", (Object[]) maps)),
                dialogue("4", modeOptions), dialogue("5", dialogue("2.3", (Object[]) metrics)),
                option("6", token, "load", null), dialogue("0"));
    }


    LeaderboardSelection choose(String action) {
        for (RankMap candidate : RankMap.values()) {
            if (action.equals("map_" + candidate.gameId)) {
                return candidate == map ? this : new LeaderboardSelection(candidate, candidate.modeFor(mode.key), type);
            }
        }
        for (Mode candidate : map.modes) {
            if (action.equals("mode_" + candidate.optionKey)) {
                return new LeaderboardSelection(map, candidate, type);
            }
        }
        for (Type candidate : TYPES) {
            if (action.equals("type_" + candidate.key)) {
                return new LeaderboardSelection(map, mode, candidate);
            }
        }
        return null;
    }

    Text mapText() { return text("map." + map.key).formatted(Formatting.AQUA); }
    Text modeText(Formatting color) { return text("mode." + map.key + "_" + mode.key).formatted(color); }
    Text typeText(Formatting color) { return text("type." + type.key).formatted(color); }

    Text valueLine(int index, String playerName, long value) {
        String name = playerName == null ? "§7N/A§r" : playerName;
        String score = playerName == null ? "§r" : type.display(value);
        return Text.literal("§e" + index + ". §r").append(Text.literal(name))
                .append(Text.literal("§7 - §r")).append(Text.literal("§e" + score + "§r"));
    }

    private static MutableText dialogue(String suffix, Object... args) {
        return text(DIALOGUE + suffix, args);
    }

    private static Text option(String suffix, String token, String action, Formatting color) {
        MutableText choice = dialogue(suffix).styled(style -> style.withClickEvent(
                new ClickEvent.RunCommand("/lobby leaderboard " + token + " " + action)));
        return color == null ? choice : choice.formatted(color);
    }

    enum Type {
        FASTEST(3, StatMetric.FASTEST_WIN_MS), WINS(12, StatMetric.WINS), TOTAL(11, StatMetric.TOTAL_ROUNDS), BEST(0, StatMetric.HIGHEST_ROUND),
        ACCURACY(4, StatMetric.HIT_RATE), HEADSHOT_RATE(5, StatMetric.HEADSHOT_RATE), KNOCKDOWNS(10, StatMetric.KNOCKDOWNS),
        REVIVES(9, StatMetric.REVIVES), KILLS(14, StatMetric.ZOMBIE_KILLS), DEATHS(1, StatMetric.DEATHS),
        DOORS(2, StatMetric.DOORS_OPENED), WINDOWS(13, StatMetric.WINDOWS_REPAIRED);

        final int key;
        final StatMetric metric;

        Type(int key, StatMetric metric) {
            this.key = key;
            this.metric = metric;
        }

        String display(long value) {
            if (this != FASTEST) {
                return metric.display(value);
            }
            long seconds = value / 1000;
            if (seconds < 3600) {
                return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            }
            return metric.display(value);
        }
    }

    enum RankMap {
        CURSED("cc", 3, 0, Formatting.GOLD, Formatting.YELLOW, List.of(new Mode("normal", 1, 0), new Mode("normal-blast", 2, 1),
                new Mode("cursed", 3, 2), new Mode("cursed-blast", 4, 3))),
        DARK("dd", 4, 1, Formatting.DARK_GRAY, Formatting.DARK_AQUA,
                List.of(new Mode("normal", 1, 4), new Mode("endless", 2, 6))),
        LAB("lab", 6, 2, Formatting.RED, Formatting.GREEN, List.of());

        final String gameId;
        final int key;
        final int optionKey;
        final Formatting color;
        final Formatting modeColor;
        final List<Mode> modes;

        RankMap(String gameId, int key, int optionKey, Formatting color, Formatting modeColor, List<Mode> modes) {
            this.gameId = gameId;
            this.key = key;
            this.optionKey = optionKey;
            this.color = color;
            this.modeColor = modeColor;
            this.modes = modes;
        }

        Mode defaultMode() { return modes.isEmpty() ? new Mode(null, 0, -1) : modes.getFirst(); }

        Mode modeFor(int key) {
            return modes.stream().filter(candidate -> candidate.key == key).findFirst().orElseGet(this::defaultMode);
        }
    }

    record Mode(String id, int key, int optionKey) {}
}
