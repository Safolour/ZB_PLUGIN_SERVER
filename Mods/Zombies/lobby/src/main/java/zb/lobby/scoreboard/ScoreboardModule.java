package zb.lobby.scoreboard;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.BlankNumberFormat;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class ScoreboardModule {
    public static final String OBJECTIVE_ID = "lobby.scoreboard";
    private static final String TITLE_KEY = "zb.mainlobby.scoreboard.0";
    private static final String PLAYERS_KEY = "zb.mainlobby.scoreboard.1";
    private static final String TIME_KEY = "zb.mainlobby.scoreboard.3";
    private static final String FOOTER_KEY = "zb.mainlobby.scoreboard.4";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("uu/M/d", Locale.ROOT);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

    private final EnumMap<Row, ScoreAccess> rows = new EnumMap<>(Row.class);
    private ScoreboardObjective objective;

    public void start(Scoreboard scoreboard, ZonedDateTime now, int playerCount) {
        for (String id : new String[]{OBJECTIVE_ID, "zb.lobby"}) {
            ScoreboardObjective previous = scoreboard.getNullableObjective(id);
            if (previous != null) {
                scoreboard.removeObjective(previous);
            }
        }
        objective = scoreboard.addObjective(OBJECTIVE_ID, ScoreboardCriterion.DUMMY, Text.translatable(TITLE_KEY),
                ScoreboardCriterion.RenderType.INTEGER, false, BlankNumberFormat.INSTANCE);
        for (Row row : Row.values()) {
            ScoreAccess score = scoreboard.getOrCreateScore(row.holder, objective);
            score.setScore(row.weight);
            rows.put(row, score);
        }
        refresh(now, playerCount);
        scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
    }

    public void refresh(ZonedDateTime now, int playerCount) {
        for (Row row : Row.values()) {
            ScoreAccess score = rows.get(row);
            Text text = row.render(now, playerCount);
            if (!text.equals(score.getDisplayText())) {
                score.setDisplayText(text);
            }
        }
    }

    public void stop(Scoreboard scoreboard) {
        if (objective != null && scoreboard.getNullableObjective(OBJECTIVE_ID) == objective) {
            scoreboard.removeObjective(objective);
        }
        objective = null;
        rows.clear();
    }

    private static Text withValue(String key, String value) {
        return Text.translatable(key).append(Text.literal(value).formatted(Formatting.GREEN));
    }

    enum Row {
        DATE(8, 0), TOP_SPACE(7, 1), PLAYERS(6, 2), TIME(4, 4), BOTTOM_SPACE(3, 5), FOOTER(1, 6);

        private final ScoreHolder holder;
        private final int weight;

        Row(int weight, int line) {
            this.weight = weight;
            this.holder = ScoreHolder.fromName("§" + line + "§r");
        }

        Text render(ZonedDateTime now, int playerCount) {
            return switch (this) {
                case DATE -> Text.literal(DATE_FORMAT.format(now)).formatted(Formatting.GRAY);
                case TOP_SPACE, BOTTOM_SPACE -> Text.empty();
                case PLAYERS -> withValue(PLAYERS_KEY, Integer.toString(playerCount));
                case TIME -> withValue(TIME_KEY, TIME_FORMAT.format(now));
                case FOOTER -> Text.translatable(FOOTER_KEY);
            };
        }
    }
}
