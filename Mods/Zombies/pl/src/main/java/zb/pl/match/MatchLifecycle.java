package zb.pl.match;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Owns match admission, the waiting countdown and the participant order for one room. */
public final class MatchLifecycle {
    private static final int TICKS_PER_SECOND = 20;

    public record Rules(int capacity, int countdownSeconds, int quickPlayers, int quickCountdownSeconds,
                        int victoryTicks, int defeatTicks) {
        public Rules {
            if (capacity < 1 || countdownSeconds < 1 || quickPlayers < 1 || quickPlayers > capacity
                    || quickCountdownSeconds < 1 || quickCountdownSeconds > countdownSeconds
                    || victoryTicks < 1 || defeatTicks < 1) {
                throw new IllegalArgumentException("Invalid match lifecycle rules");
            }
        }

        public Rules withCapacity(int capacity) {
            return new Rules(capacity, countdownSeconds, Math.min(quickPlayers, capacity),
                    quickCountdownSeconds, victoryTicks, defeatTicks);
        }
    }

    public enum Phase { WAITING, RUNNING, FINISHING }
    public enum Admission { WAITING, RESUMING, RETURNING, SPECTATOR, FULL }
    public sealed interface Event {
        record Countdown(int seconds) implements Event {}
        record Cancelled() implements Event {}
        record Started(List<UUID> players) implements Event {}
        record Finished() implements Event {}
    }

    private final Rules rules;
    private final boolean manualStart;
    private final Set<UUID> waiting = new LinkedHashSet<>();
    private final Set<UUID> present = new LinkedHashSet<>();
    private List<UUID> participants = List.of();
    private Phase phase = Phase.WAITING;
    private int countdown = -1;
    private int countdownTicks;
    private int elapsedTicks;
    private int finishTicks;

    public MatchLifecycle(Rules rules) { this(rules, false); }

    public MatchLifecycle(Rules rules, boolean manualStart) {
        this.rules = Objects.requireNonNull(rules);
        this.manualStart = manualStart;
    }

    public Admission join(UUID player) {
        if (phase != Phase.WAITING) {
            if (!participants.contains(player)) return Admission.SPECTATOR;
            return present.add(player) ? Admission.RETURNING : Admission.RESUMING;
        }
        if (waiting.contains(player)) return Admission.WAITING;
        if (waiting.size() == rules.capacity()) return Admission.FULL;
        waiting.add(player);
        return Admission.WAITING;
    }

    public Event waitingArrival() {
        if (manualStart) return null;
        if (countdown < 0) return beginCountdown(rules.countdownSeconds());
        if (waiting.size() >= rules.quickPlayers() && countdown > rules.quickCountdownSeconds()) {
            return beginCountdown(rules.quickCountdownSeconds());
        }
        return null;
    }

    public Event leave(UUID player) {
        present.remove(player);
        if (!waiting.remove(player) || !waiting.isEmpty()) return null;
        countdown = -1;
        countdownTicks = 0;
        return new Event.Cancelled();
    }

    public void finish() { finish(false); }

    public void finish(boolean victory) {
        if (phase != Phase.RUNNING) return;
        phase = Phase.FINISHING;
        finishTicks = victory ? rules.victoryTicks() : rules.defeatTicks();
    }

    public void reset() {
        waiting.clear();
        participants = List.of();
        present.clear();
        countdown = -1;
        countdownTicks = 0;
        elapsedTicks = 0;
        finishTicks = 0;
        phase = Phase.WAITING;
    }

    public Event tick() {
        if (phase == Phase.FINISHING) {
            return --finishTicks == 0 ? new Event.Finished() : null;
        }
        if (phase == Phase.RUNNING) {
            if (hasPresentParticipants()) elapsedTicks++;
            return null;
        }
        if (countdown < 0 || --countdownTicks > 0) return null;
        if (--countdown == 0) return startNow();
        return beginCountdown(countdown);
    }

    public Event.Started startNow() {
        if (phase != Phase.WAITING || waiting.isEmpty()) return null;
        phase = Phase.RUNNING;
        participants = List.copyOf(waiting);
        present.addAll(waiting);
        waiting.clear();
        countdown = -1;
        return new Event.Started(participants);
    }

    private Event.Countdown beginCountdown(int seconds) {
        countdown = seconds;
        countdownTicks = TICKS_PER_SECOND;
        return new Event.Countdown(seconds);
    }

    public int capacity() { return rules.capacity(); }
    public int waitingPlayers() { return waiting.size(); }
    public boolean isWaiting(UUID player) { return waiting.contains(player); }
    public boolean isParticipant(UUID player) { return participants.contains(player); }
    public boolean isPresent(UUID player) { return present.contains(player); }
    public boolean hasPresentParticipants() { return !present.isEmpty(); }
    public int countdown() { return countdown; }
    public int elapsedTicks() { return elapsedTicks; }
    public Phase phase() { return phase; }
}
