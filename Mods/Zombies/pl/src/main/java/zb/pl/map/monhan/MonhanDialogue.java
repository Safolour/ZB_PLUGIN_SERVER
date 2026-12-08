package zb.pl.map.monhan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;

/** Uses vanilla trigger feedback, with per-player page and authorized options held in Java. */
final class MonhanDialogue {
    private static final String PREFIX = "zb.dialog.monhan.";
    private static final String TRIGGER = "dialogue.trigger";
    private final ServerWorld world;
    private final Scoreboard board;
    private final Map<UUID, Page> pages = new HashMap<>();
    private ScoreboardObjective objective;

    private record Page(int key, Map<Integer, Runnable> choices) {}

    MonhanDialogue(ServerWorld world) {
        this.world = world;
        board = world.getScoreboard();
    }

    void start() {
        var previous = board.getNullableObjective(TRIGGER);
        if (previous != null) board.removeObjective(previous);
        objective = board.addObjective(TRIGGER, ScoreboardCriterion.TRIGGER, Text.literal(TRIGGER),
                ScoreboardCriterion.RenderType.INTEGER, false, null);
    }

    void begin(ServerPlayerEntity player) {
        var old = pages.get(player.getUuid());
        int key = world.getRandom().nextBetween(100_000, 2_000_000_000);
        if (old != null && Math.abs(key - old.key) < 100) key += 100;
        pages.put(player.getUuid(), new Page(key, new HashMap<>()));
        var score = board.getOrCreateScore(player, objective);
        score.setScore(0);
        score.unlock();
        send(player, Text.translatable(PREFIX + "n1"));
    }

    void tick(Predicate<ServerPlayerEntity> active, MonhanActor actor, int round) {
        if (objective == null) return;
        for (var player : world.getPlayers()) {
            Page page = pages.get(player.getUuid());
            if (page == null) continue;
            if (!active.test(player)) {
                close(player);
                continue;
            }
            if (!actor.nearby(player)) {
                close(player);
                send(player, Text.translatable(PREFIX + "n1"));
                String phase = round < 21 ? "4" : round <= 40 ? "5" : "6";
                send(player, speech(caption("away." + phase + "." + world.getRandom().nextInt(3))));
                continue;
            }
            var score = board.getOrCreateScore(player, objective);
            int value = score.getScore();
            if (value != 0) score.setScore(0);
            score.unlock();
            if (value == 0) continue;
            Runnable action = page.choices.get(value - page.key);
            if (action != null) action.run();
        }
    }

    void choice(ServerPlayerEntity player, int color, String key, int index, Runnable action) {
        choice(player, color, caption(key), index, action);
    }

    void choice(ServerPlayerEntity player, int color, Text label, int index, Runnable action) {
        send(player, clickable(player, Text.translatable(PREFIX + color, label), index, action));
    }

    Text clickable(ServerPlayerEntity player, Text label, int index, Runnable action) {
        Page page = pages.get(player.getUuid());
        page.choices.put(index, action);
        var click = new ClickEvent.RunCommand("/trigger " + TRIGGER + " set " + (page.key + index));
        return label.copy().styled(style -> style.withClickEvent(click));
    }

    static Text caption(String key, Object... args) { return Text.translatable(PREFIX + "text." + key, args); }

    static void say(ServerPlayerEntity player, String key, Object... args) { say(player, caption(key, args)); }

    static void say(ServerPlayerEntity player, Text message) {
        send(player, Text.translatable(PREFIX + "n").append(speech(message)).append(Text.translatable(PREFIX + "n")));
    }

    static void gap(ServerPlayerEntity player) { send(player, Text.translatable(PREFIX + "n0")); }
    static void send(ServerPlayerEntity player, Text text) { player.sendMessage(text, false); }

    static Text name() { return Text.translatable("zb.zombie.name.monhan").withColor(0xff674e); }
    private static Text speech(Text message) { return Text.translatable(PREFIX + "0", name(), message); }

    void close(ServerPlayerEntity player) {
        pages.remove(player.getUuid());
        if (objective != null) board.removeScore(player, objective);
    }

    void stop() {
        pages.clear();
        if (objective != null) board.removeObjective(objective);
        objective = null;
    }
}
