package zb.pl.presentation;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.BlankNumberFormat;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.economy.MatchEconomy;
import zb.pl.player.PlayerRecovery;
import zb.pl.match.MatchLifecycle;

/** Owns the original waiting and in-game sidebar layout. */
public final class MatchSidebar {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uu/M/d");
    private static final ZoneId DATE_ZONE = ZoneId.of("Asia/Shanghai");
    private final Scoreboard board;
    private final int capacity;
    private final boolean countOnly;
    private final NumberFormat gold = NumberFormat.getIntegerInstance(Locale.US);
    private final Map<Integer, ScoreAccess> rows = new LinkedHashMap<>();
    private final Map<UUID, String> participantNames = new LinkedHashMap<>();
    private ScoreboardObjective objective;

    public MatchSidebar(Scoreboard board, int capacity, boolean countOnly) {
        this.board = board;
        this.capacity = capacity;
        this.countOnly = countOnly;
        waiting();
    }

    public void waiting() {
        stop();
        setup("waitlobby.scoreboard", true, 8, 7, 6, 5, 4, 3, 2, 1);
        show(6, Text.translatable("zb.waitlobby.scoreboard.1").append(Text.translatable("zb.game.scoreboard.map.lab")));
        show(1, Text.translatable("zb.waitlobby.scoreboard.4"));
        waitState(0, -1);
    }

    public void ended() { show(22, Text.translatable("zb.game.scoreboard.8")); }

    public void waitState(int players, int countdown) {
        show(8, date());
        String count = countOnly ? Integer.toString(players)
                : " " + players + "/" + (capacity == Integer.MAX_VALUE ? "∞" : capacity);
        show(5, Text.translatable("zb.waitlobby.scoreboard.2").append(color(count, Formatting.GREEN)));
        show(3, countdown < 0 ? Text.translatable("zb.waitlobby.scoreboard.5")
                : Text.translatable("zb.waitlobby.scoreboard.3").append(color(" " + countdown + "s", Formatting.GREEN)));
    }

    public void running(Map<UUID, String> names, MatchLifecycle lifecycle, MatchEconomy economy, PlayerRecovery recovery) {
        remove("waitlobby.scoreboard");
        names.entrySet().stream().limit(5).forEachOrdered(entry -> participantNames.put(entry.getKey(), entry.getValue()));
        setup("game.scoreboard", false, 24, 23, 22, 21, 20, 5, 4, 3, 2, 1);
        int weight = 15;
        for (UUID player : participantNames.keySet()) {
            addRow(weight--);
        }
        show(3, Text.translatable("zb.game.scoreboard.4").append(Text.translatable("zb.game.scoreboard.map.lab")));
        show(1, Text.translatable("zb.game.scoreboard.5"));
        gameState(lifecycle, economy, recovery);
    }

    public void round(int round, int remaining, Integer temperature) {
        var title = Text.translatable("zb.game.scoreboard.1", Text.literal(Integer.toString(round)).formatted(Formatting.RED, Formatting.BOLD));
        if (temperature != null) title.append(Text.translatable("zb.game.scoreboard.1.0", color(Integer.toString(temperature), Formatting.RED)));
        show(22, title);
        remainingEnemies(remaining);
    }

    public void remainingEnemies(int remaining) {
        show(21, Text.translatable("zb.game.scoreboard.2").append(color(" " + remaining, Formatting.GREEN)));
    }

    public void gameState(MatchLifecycle lifecycle, MatchEconomy economy, PlayerRecovery recovery) {
        clock(lifecycle.elapsedTicks());
        participants(lifecycle, economy, recovery);
    }

    public void clock(int elapsedTicks) {
        show(24, date());
        int seconds = elapsedTicks / 20;
        String clock = seconds < 3600 ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
        show(4, Text.translatable("zb.game.scoreboard.3").append(color(clock, Formatting.GREEN)));
    }

    public void participants(MatchLifecycle lifecycle, MatchEconomy economy, PlayerRecovery recovery) {
        int weight = 15;
        for (var player : participantNames.entrySet()) {
            UUID id = player.getKey();
            Text value = !lifecycle.isPresent(id) ? Text.translatable("zb.game.scoreboard.player.quit") : switch (recovery.state(id)) {
                case DOWNED -> Text.translatable("zb.game.scoreboard.player.revive");
                case DEAD -> Text.translatable("zb.game.scoreboard.player.dead");
                case null, default -> color(gold.format(economy.balance(id)), Formatting.GOLD);
            };
            show(weight--, participantLine(player.getValue(), value));
        }
    }

    public void stop() {
        remove("waitlobby.scoreboard");
        remove("game.scoreboard");
        rows.clear();
        participantNames.clear();
    }

    private void setup(String id, boolean blank, int... weights) {
        rows.clear();
        objective = board.addObjective(id, ScoreboardCriterion.DUMMY, Text.translatable("zb." + id + ".0"),
                ScoreboardCriterion.RenderType.INTEGER, false, blank ? BlankNumberFormat.INSTANCE : null);
        for (int weight : weights) addRow(weight);
        board.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, objective);
    }

    private void addRow(int weight) {
        var row = board.getOrCreateScore(ScoreHolder.fromName("pl.row." + weight), objective);
        row.setScore(weight);
        row.setDisplayText(Text.empty());
        rows.put(weight, row);
    }

    private void show(int weight, Text caption) {
        var row = rows.get(weight);
        if (!caption.equals(row.getDisplayText())) row.setDisplayText(caption);
    }

    private void remove(String id) {
        var previous = board.getNullableObjective(id);
        if (previous != null) board.removeObjective(previous);
    }

    static Text participantLine(String name, Text value) {
        return Text.literal(name).formatted(Formatting.WHITE)
                .append(Text.translatable("zb.game.scoreboard.player.separator").formatted(Formatting.WHITE))
                .append(value);
    }

    private static Text date() { return color(DATE.format(LocalDate.now(DATE_ZONE)), Formatting.GRAY); }
    private static Text color(String message, Formatting color) { return Text.literal(message).formatted(color); }
}
