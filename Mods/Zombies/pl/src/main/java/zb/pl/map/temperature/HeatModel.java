package zb.pl.map.temperature;

/** Fixed-point calculation from the old lab, in units of 1/100000 °C. */
public final class HeatModel {
    private static final int DEGREE = 100_000;
    private long heat;
    private int encounterTicks;
    private int round;
    private boolean guardian, chase, suspended;

    public void round(int next) {
        round = next;
        encounterTicks = 0;
        guardian = false;
        chase = false;
        suspended = false;
        if (!showsTemperature()) heat = 0;
    }

    public void guardian(boolean active) { guardian = active; }
    public void chase(boolean active) { chase = active; }
    public void suspended(boolean value) { suspended = value; }
    public int round() { return round; }
    public boolean showsTemperature() { return round >= 21 && round <= 40; }
    public boolean effectsActive() { return showsTemperature() && !suspended; }

    public void tick(int mobs, int flames, int guardianTargets) {
        if (!effectsActive()) return;
        if (round == 40) {
            if (++encounterTicks >= (chase ? 12 : 300)) {
                encounterTicks = 0;
                add(DEGREE);
            }
        } else if (round == 30 && guardian) {
            add(100L + 23L * flames + 33L * guardianTargets);
        } else {
            add(180L + 33L * mobs + 23L * flames);
        }
    }

    public void playerHit() {
        if (!effectsActive() || round == 40) return;
        add(round == 30 && guardian ? 3600 : 600);
    }

    public void raise(int degrees) {
        if (effectsActive()) add((long) degrees * DEGREE);
    }

    public void purify(int degrees) {
        if (!effectsActive()) return;
        long fractional = heat % DEGREE;
        heat = Math.max(0, heat / DEGREE - degrees) * DEGREE + fractional;
    }

    public int temperature() { return showsTemperature() ? (int) (heat / DEGREE) : 0; }

    public int tier() {
        int temp = effectsActive() ? temperature() : 0;
        if (temp >= 100) return 5;
        if (temp >= 81) return 4;
        if (temp >= 61) return 3;
        if (temp >= 41) return 2;
        return temp >= 21 ? 1 : 0;
    }

    public int gunPercent() {
        int threshold = tier();
        return threshold >= 3 ? 40 : threshold >= 1 ? 70 : 100;
    }

    public boolean naturalHealing() { return tier() < 2; }

    private void add(long units) { heat = Math.min(100L * DEGREE, heat + units); }
}
