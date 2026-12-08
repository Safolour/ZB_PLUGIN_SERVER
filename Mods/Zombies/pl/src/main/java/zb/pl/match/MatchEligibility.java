package zb.pl.match;

/** Fixed room policy and the inputs captured when a PL match starts. */
public final class MatchEligibility {
    public enum Reason { CHEATS, ATTRIBUTES, PRIVILEGED_COMMAND }

    private final boolean cheats;
    private boolean privilegedCommand;
    private boolean noticeShown;
    private MatchMultipliers startedWith = MatchMultipliers.STANDARD;

    public MatchEligibility(boolean cheats) { this.cheats = cheats; }

    public void started(MatchMultipliers values) { startedWith = values; }

    public boolean privilegedCommand(boolean matchRunning) {
        if (!matchRunning || reason() != null || privilegedCommand) return false;
        privilegedCommand = true;
        return true;
    }

    /** Priority is fixed: room cheats, start-time multipliers, then a command used in a ranked match. */
    public Reason reason() {
        if (cheats) return Reason.CHEATS;
        if (!startedWith.equals(MatchMultipliers.STANDARD)) return Reason.ATTRIBUTES;
        return privilegedCommand ? Reason.PRIVILEGED_COMMAND : null;
    }

    /** Each match-level ineligibility reason is announced once, at its first valid trigger. */
    public Reason announceOnce() {
        Reason current = reason();
        if (current == null || noticeShown) return null;
        noticeShown = true;
        return current;
    }

    public boolean eligible() { return reason() == null; }

    public void reset() {
        privilegedCommand = false;
        noticeShown = false;
        startedWith = MatchMultipliers.STANDARD;
    }
}
