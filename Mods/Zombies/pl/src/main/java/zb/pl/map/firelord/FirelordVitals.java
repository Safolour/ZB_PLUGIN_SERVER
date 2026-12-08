package zb.pl.map.firelord;

import zb.pl.mob.BossHealth;

/** Health remains on the same fighter while the two mandatory shield phases are running. */
final class FirelordVitals {
    enum Phase { ASSAULT, NEUTRALIZATION, ECLIPSE, LEGION, ESCAPE, DEFEATED }
    static final int MAX_HEALTH = 50_000;
    static final int FIRST_SHIELD_AT = 33_333;
    static final int SECOND_SHIELD_AT = 16_666;
    private Phase phase = Phase.ASSAULT;
    private final BossHealth health = new BossHealth(MAX_HEALTH);

    Phase phase() { return phase; }
    int health() { return health.current(); }

    boolean damage(int amount) {
        if (phase != Phase.ASSAULT && phase != Phase.ECLIPSE) return false;
        int limit = phase == Phase.ASSAULT ? FIRST_SHIELD_AT : SECOND_SHIELD_AT;
        health.damage(amount, limit);
        return true;
    }

    boolean beginShield(boolean abilityBusy) {
        if (abilityBusy) return false;
        if (phase == Phase.ASSAULT && health.current() == FIRST_SHIELD_AT) {
            phase = Phase.NEUTRALIZATION;
            return true;
        }
        if (phase == Phase.ECLIPSE && health.current() == SECOND_SHIELD_AT) {
            phase = Phase.LEGION;
            return true;
        }
        return false;
    }

    void disarmShield() {
        phase = switch (phase) {
            case NEUTRALIZATION -> Phase.ECLIPSE;
            case LEGION -> Phase.ESCAPE;
            default -> throw new IllegalStateException("Firelord is not shielded: " + phase);
        };
    }

    void debugDefeat() {
        health.deplete();
        phase = Phase.DEFEATED;
    }

    void escapeEnded() {
        if (phase != Phase.ESCAPE) throw new IllegalStateException("Firelord escape has not begun");
        health.deplete();
        phase = Phase.DEFEATED;
    }
}
