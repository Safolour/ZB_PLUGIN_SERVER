package zb.pl.mob;

/** Mutable armor of a combat target, measured against its original armor grade. */
public final class CombatArmor {
    private final int minimumAfterCut;
    private final int cutPerHit;
    private int points;
    private int remainderCut;
    private int remainderRepair;

    public enum CutProfile { STANDARD, REINFORCED }

    public CombatArmor(int initial) { this(initial, CutProfile.STANDARD); }

    public CombatArmor(int initial, CutProfile profile) {
        points = initial;
        minimumAfterCut = switch (profile) {
            case STANDARD -> initial / 2;
            case REINFORCED -> (initial * 75 + 99) / 100;
        };
        cutPerHit = profile == CutProfile.REINFORCED ? initial : initial * 2;
    }

    public void cut() {
        if (points <= minimumAfterCut) return;
        remainderCut += cutPerHit;
        points = Math.max(minimumAfterCut, points - remainderCut / 200);
        remainderCut = points == minimumAfterCut ? 0 : remainderCut % 200;
    }

    public void repair(int hundredths) {
        if (points < 100) {
            remainderRepair += hundredths;
            points = Math.min(100, points + remainderRepair / 100);
            remainderRepair %= 100;
        }
        if (points == 100) remainderRepair = 0;
    }

    public void setPoints(int points) {
        this.points = points;
        if (points == 100) remainderRepair = 0;
    }

    public int reduce(int damageTenths) {
        return (int) ((long) damageTenths * (10_000 - points * 100 - remainderRepair) / 10_000);
    }
}
