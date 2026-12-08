package zb.pl.match;

public record MatchMultipliers(int resistance, int damage) {
    public static final MatchMultipliers STANDARD = new MatchMultipliers(100, 100);

    public MatchMultipliers {
        resistance = clamp(resistance);
        damage = clamp(damage);
    }

    private static int clamp(int value) { return Math.clamp(value, 20, 180); }

    public int incomingPercent() { return 200 - resistance; }
}
