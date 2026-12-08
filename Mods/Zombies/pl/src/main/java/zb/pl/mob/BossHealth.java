package zb.pl.mob;

/** Authoritative boss health in the map's damage units. A phase can specify its own health floor. */
public final class BossHealth {
    private final int maximum;
    private int current;

    public BossHealth(int maximum) {
        if (maximum <= 0) throw new IllegalArgumentException("Boss maximum health must be positive");
        this.maximum = maximum;
        current = maximum;
    }

    public int maximum() { return maximum; }
    public int current() { return current; }
    public boolean depleted() { return current == 0; }

    public int damage(int amount) { return damage(amount, 0); }

    public int damage(int amount, int floor) {
        int lowerBound = Math.clamp(floor, 0, current);
        current = (int) Math.clamp((long) current - amount, lowerBound, maximum);
        return current;
    }

    public void deplete() { current = 0; }
}
