package zb.pl.map.guardian;

import java.util.List;
import zb.pl.map.guardian.GuardianFighter.Move;

/** Both guardians use one attack cursor and cooldown in each paired battle. */
final class PairedGuardianPlan {
    private static final int OPENING_PAUSE = 20;
    private static final List<Beat> FIRST_PAIR = List.of(
            travel(Move.TRAVEL, Move.TRAVEL), new Beat(Move.SUSPENSE, Move.LABYRINTH, 80, true, true),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.MISSILE, Move.TRAVEL, 160),
            travel(Move.TRAVEL, null), attack(Move.TRAVEL, Move.ATTRACT, 160),
            travel(null, Move.TRAVEL), attack(Move.LASER, Move.TRAVEL, 200),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.SUSPENSE, Move.TWILIGHT, 80),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.SHOCKWAVE, Move.TRAVEL, 160),
            travel(Move.TRAVEL, null), attack(Move.TRAVEL, Move.ECLIPSE, 130),
            travel(null, Move.TRAVEL), attack(Move.TRAVEL, Move.LASER, 200));
    private static final List<Beat> SECOND_PAIR = List.of(
            travel(Move.TRAVEL, Move.TRAVEL), new Beat(Move.SHOCKWAVE, Move.ATTRACT, 200, false, true),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.MISSILE, Move.ECLIPSE, 270),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.SUSPENSE, Move.LABYRINTH, 80),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.MISSILE, Move.ATTRACT, 270),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.SUSPENSE, Move.TWILIGHT, 80),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.SHOCKWAVE, Move.ECLIPSE, 200),
            travel(Move.TRAVEL, Move.TRAVEL), attack(Move.LASER, Move.LASER, 300),
            travel(Move.TRAVEL, Move.TRAVEL));
    private final List<Beat> sequence;
    private final int fallbackDelay;
    private int next, delay;
    private boolean waitingOnTravel;

    PairedGuardianPlan(int phase) {
        if (phase != 2 && phase != 3) throw new IllegalArgumentException("Not a paired guardian battle: " + phase);
        sequence = phase == 2 ? FIRST_PAIR : SECOND_PAIR;
        fallbackDelay = phase == 2 ? 120 : 170;
        // The first tick is the surfacing tick itself. The first move is 20 ticks after it.
        delay = OPENING_PAUSE + 1;
    }

    boolean readyToSink() { return !waitingOnTravel && delay == 0; }

    Beat tick(boolean traveling, boolean bothSpent, boolean canSummon) {
        if (waitingOnTravel) {
            if (traveling) return null;
            waitingOnTravel = false;
            delay = 20;
        }
        if (delay > 0 && --delay > 0) return null;
        if (bothSpent) return null;
        if (next == sequence.size()) {
            next = 0;
            return null;
        }
        var beat = sequence.get(next++);
        if (beat.crimson() == Move.SUSPENSE && !canSummon) {
            beat = new Beat(Move.MISSILE, beat.warped(), fallbackDelay, beat.extraTwilight(), beat.curse());
        }
        waitingOnTravel = beat.delay() == 0;
        delay = beat.delay();
        return beat;
    }

    record Beat(Move crimson, Move warped, int delay, boolean extraTwilight, boolean curse) { }

    private static Beat travel(Move crimson, Move warped) { return attack(crimson, warped, 0); }
    private static Beat attack(Move crimson, Move warped, int delay) { return new Beat(crimson, warped, delay, false, false); }
}
