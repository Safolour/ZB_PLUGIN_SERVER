package zb.pl.player;

import java.util.UUID;

/** Downed countdown and one assigned rescuer, independent of connection and rendering. */
final class RecoveryTimer {
    static final int BLEED_OUT_TICKS = 500;
    static final int REVIVE_TICKS = 30;
    static final int FAST_REVIVE_TICKS = 10;
    static final int REVIVE_COOLDOWN_TICKS = 100;
    enum Update { CONTINUING, RESCUED, DEAD }
    enum Method { CLICK, SNEAK }

    private UUID rescuer;
    private Method method;
    private int ticks = BLEED_OUT_TICKS;

    void start(UUID player, boolean fastRevive, int cooldownTicks) {
        start(player, Method.SNEAK, fastRevive, cooldownTicks);
    }

    void start(UUID player, Method method, boolean fastRevive, int cooldownTicks) {
        rescuer = player;
        this.method = method;
        ticks = fastRevive && cooldownTicks == 0 ? FAST_REVIVE_TICKS : REVIVE_TICKS;
    }

    void cancel() {
        rescuer = null;
        method = null;
        ticks = BLEED_OUT_TICKS;
    }

    Update tick() {
        if (ticks > 0) {
            ticks--;
            return Update.CONTINUING;
        }
        return rescuer == null ? Update.DEAD : Update.RESCUED;
    }

    UUID rescuer() { return rescuer; }
    Method method() { return method; }
    int ticks() { return ticks; }
    String seconds() { return ticks / 20 + "." + ticks % 20 / 2; }
}
