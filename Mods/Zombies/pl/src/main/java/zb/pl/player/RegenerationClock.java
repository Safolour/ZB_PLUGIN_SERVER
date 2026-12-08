package zb.pl.player;

/** Passive health recovery. Temperature can suppress the natural half without disabling the perk. */
final class RegenerationClock {
    private static final int NORMAL = 25;
    private static final int ENHANCED = 12;
    private int remaining = -1;

    enum Update { IDLE, INDICATOR, HEAL }

    void reset(boolean fastRegeneration) {
        remaining = fastRegeneration ? ENHANCED : NORMAL;
    }

    Update tick(boolean naturalHealing, boolean fastRegeneration) {
        if (!naturalHealing && !fastRegeneration) return Update.IDLE;
        int interval = naturalHealing && fastRegeneration ? ENHANCED : NORMAL;
        if (remaining < 0) remaining = interval;
        if (interval == ENHANCED) remaining = Math.min(remaining, ENHANCED);
        remaining--;
        if (remaining == 0) return Update.HEAL;
        return remaining > 0 ? Update.INDICATOR : Update.IDLE;
    }
}
