package zb.pl.settings;

import java.sql.SQLException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static zb.pl.settings.PlPreferences.Detail;
import static zb.pl.settings.PlPreferences.Preference;

/** Keeps vanilla /trigger input and the original chat rows while persistence runs off-thread. */
public final class PlSettings {
    private static final Logger LOG = LoggerFactory.getLogger("zb_pl/settings");
    private static final String TEXT = "zb.settings.tellraw.";
    private final MinecraftServer server;
    private final Store store;
    private final Executor storage;
    private final Consumer<ServerPlayerEntity> leave;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<Trigger, ScoreboardObjective> triggers = new EnumMap<>(Trigger.class);

    public interface Store {
        PlPreferences load(UUID player) throws SQLException;
        PlPreferences set(UUID player, Preference key, int value) throws SQLException;
    }

    private enum Trigger {
        OPEN("setting"), ACTION("setting.action"), VISION("nightvision"), PARTICLE("particle"), QUIT("quit");
        final String objective;
        Trigger(String objective) { this.objective = objective; }
    }

    public PlSettings(MinecraftServer server, Store store, Executor storage, Consumer<ServerPlayerEntity> leave) {
        this.server = server;
        this.store = store;
        this.storage = storage;
        this.leave = leave;
        var board = server.getScoreboard();
        for (var trigger : Trigger.values()) {
            var stale = board.getNullableObjective(trigger.objective);
            if (stale != null) board.removeObjective(stale);
            triggers.put(trigger, board.addObjective(trigger.objective, ScoreboardCriterion.TRIGGER, Text.literal(trigger.objective),
                    ScoreboardCriterion.RenderType.INTEGER, false, null));
        }
    }

    public PlPreferences preferences(UUID id) {
        var session = sessions.get(id);
        return session == null ? PlPreferences.DEFAULT : session.preferences;
    }

    public void joined(ServerPlayerEntity player) {
        var session = new Session(player);
        sessions.put(player.getUuid(), session);
        for (var objective : triggers.values()) {
            var score = server.getScoreboard().getOrCreateScore(player, objective);
            score.setScore(0);
            score.unlock();
        }
        storage.execute(() -> {
            try {
                var entry = store.load(player.getUuid());
                server.execute(() -> accept(session, entry, 0, false));
            } catch (SQLException e) {
                server.execute(() -> problem(session, e));
            }
        });
    }

    public void disconnected(ServerPlayerEntity player) {
        var known = sessions.get(player.getUuid());
        if (known != null && known.player == player) {
            discardVision(known);
            sessions.remove(player.getUuid());
        }
        for (var objective : triggers.values()) server.getScoreboard().removeScore(player, objective);
    }

    public int open(ServerPlayerEntity player) {
        var session = sessions.get(player.getUuid());
        if (session == null) return 0;
        if (!session.ready) session.openOnLoad = true;
        else menu(session);
        return 1;
    }

    public void tick() {
        for (var session : List.copyOf(sessions.values())) {
            for (var trigger : Trigger.values()) {
                var score = server.getScoreboard().getOrCreateScore(session.player, triggers.get(trigger));
                if (!current(session)) break;
                if (!score.isLocked()) continue;
                int value = score.getScore();
                score.setScore(0);
                score.unlock();
                switch (trigger) {
                    case OPEN -> { if (value != 0) open(session.player); }
                    case ACTION -> action(session, value);
                    case VISION -> submit(session, Preference.VISION, normalizeVision(value), false);
                    case PARTICLE -> submit(session, Preference.OTHER, normalizeParticle(value), false);
                    case QUIT -> { if (value != 0) leave.accept(session.player); }
                }
            }
            if (session.preferences.nightVision() && server.getTicks() % 20 == 0) vision(session);
        }
    }

    public void stop() {
        sessions.values().forEach(PlSettings::discardVision);
        sessions.clear();
        triggers.values().forEach(server.getScoreboard()::removeObjective);
        triggers.clear();
    }

    private void action(Session session, int action) {
        switch (action) {
            case 1 -> submit(session, Preference.VISION, 1, true);
            case 2 -> submit(session, Preference.VISION, 0, true);
            case 3 -> submit(session, Preference.OTHER, 1, true);
            case 4 -> submit(session, Preference.OTHER, 0, true);
            case 5 -> submit(session, Preference.OTHER, 2, true);
            case 6 -> leave.accept(session.player);
            case 7 -> submit(session, Preference.WEAPON, 1, true);
            case 8 -> submit(session, Preference.WEAPON, 0, true);
            case 9 -> submit(session, Preference.WEAPON, 2, true);
            default -> { }
        }
    }

    private void submit(Session session, Preference key, int value, boolean show) {
        int serial = ++session.writes;
        storage.execute(() -> {
            try {
                var snapshot = store.set(session.player.getUuid(), key, value);
                server.execute(() -> accept(session, snapshot, serial, show));
            } catch (SQLException e) {
                server.execute(() -> problem(session, e));
            }
        });
    }

    private void accept(Session session, PlPreferences value, int serial, boolean show) {
        if (!current(session) || serial < session.applied) return;
        session.applied = serial;
        session.ready = true;
        PlPreferences previous = session.preferences;
        session.preferences = value;
        boolean visionChanged = previous.nightVision() != value.nightVision();
        if (show || session.openOnLoad) menu(session);
        if (visionChanged) {
            if (value.nightVision()) vision(session);
            else discardVision(session);
        }
        if (serial > 0) notifyChangedPreferences(session, previous, value);
        session.openOnLoad = false;
    }

    static int normalizeVision(int value) { return value == 1 ? 1 : 0; }

    /** The datapack resets values outside its three particle levels to the high-detail default. */
    static int normalizeParticle(int value) { return value < 0 || value > 2 ? 0 : value; }

    static List<Feedback> feedbackFor(PlPreferences previous, PlPreferences current) {
        var feedback = new java.util.ArrayList<Feedback>(2);
        if (previous.nightVision() != current.nightVision()) {
            feedback.add(new Feedback("zb.nightvision.tellraw." + (current.nightVision() ? 2 : 1), null));
        }
        if (previous.otherParticles() != current.otherParticles()) {
            feedback.add(new Feedback("zb.particle.tellraw.1", "zb.particle.setting." + current.otherParticles().ordinal()));
        }
        return List.copyOf(feedback);
    }

    private static void notifyChangedPreferences(Session session, PlPreferences previous, PlPreferences current) {
        for (var feedback : feedbackFor(previous, current)) {
            Text message = feedback.argumentKey() == null ? Text.translatable(feedback.translationKey())
                    : Text.translatable(feedback.translationKey(), Text.translatable(feedback.argumentKey()));
            session.player.sendMessage(message, false);
            settingPling(session.player);
        }
    }

    record Feedback(String translationKey, String argumentKey) {}

    private static void settingPling(ServerPlayerEntity player) {
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
    }

    private void problem(Session session, SQLException failure) {
        LOG.error("Cannot load or save PL room settings", failure);
        if (!current(session)) return;
        session.ready = true;
        session.player.sendMessage(Text.translatable("zb.lobby.settings.unavailable").formatted(Formatting.RED), false);
        if (session.openOnLoad) menu(session);
        session.openOnLoad = false;
    }

    private boolean current(Session session) { return sessions.get(session.player.getUuid()) == session; }

    private static void vision(Session session) {
        var effect = session.player.getStatusEffect(StatusEffects.NIGHT_VISION);
        if (effect != null && effect != session.appliedVision) return;
        if (effect != null && effect.getDuration() > 500) return;
        session.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
        session.appliedVision = session.player.getStatusEffect(StatusEffects.NIGHT_VISION);
    }

    private static void discardVision(Session session) {
        if (session.appliedVision != null && !session.appliedVision.isInfinite()
                && session.player.getStatusEffect(StatusEffects.NIGHT_VISION) == session.appliedVision) {
            session.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
        session.appliedVision = null;
    }

    private static void menu(Session session) {
        PlPreferences settings = session.preferences;
        List<Text> rows = List.of(Text.translatable("zb.dialog.monhan.n1"), plain(1), plain(2),
                plain(3, grey(9), grey(10), grey(11)),
                plain(4, button(19, 1, settings.nightVision() ? Formatting.GREEN : Formatting.GRAY),
                        button(20, 2, settings.nightVision() ? Formatting.GRAY : Formatting.RED)),
                detail(5, 7, settings.weaponParticles()), detail(6, 3, settings.otherParticles()),
                plain(2), plain(7, button(8, 6, null)), plain(2));
        for (var line : rows) session.player.sendMessage(line, false);
    }

    private static Text detail(int row, int first, Detail value) {
        return plain(row, button(12, first, value == Detail.FEWER ? Formatting.YELLOW : Formatting.GRAY),
                button(13, first + 1, value == Detail.ALL ? Formatting.GREEN : Formatting.GRAY),
                button(14, first + 2, value == Detail.OFF ? Formatting.RED : Formatting.GRAY));
    }

    private static Text plain(int key, Object... args) { return Text.translatable(TEXT + key, args); }
    private static Text grey(int key) { return plain(key).copy().formatted(Formatting.GRAY); }

    private static Text button(int key, int action, Formatting color) {
        var text = plain(key).copy().styled(style -> style.withClickEvent(new ClickEvent.RunCommand("/trigger setting.action set " + action)));
        return color == null ? text : text.formatted(color);
    }

    private static final class Session {
        final ServerPlayerEntity player;
        PlPreferences preferences = PlPreferences.DEFAULT;
        StatusEffectInstance appliedVision;
        int writes, applied;
        boolean ready, openOnLoad;

        Session(ServerPlayerEntity player) { this.player = player; }
    }
}
