package zb.pl.match;

import java.util.List;
import java.util.function.Consumer;

/** Dispatches one authored wave at a time as the active match ticks. */
public final class WaveClock<W extends WaveClock.Step> {
    public interface Step {
        int wave();
        int time();
        int unspawned();
    }

    private final List<W> waves;
    private int unspawned;
    private int next;
    private int ticks;

    public WaveClock(List<W> waves) {
        this.waves = List.copyOf(waves);
        unspawned = this.waves.stream().mapToInt(Step::unspawned).sum();
    }

    public void tick(Consumer<W> advance) {
        if (next >= waves.size()) {
            if (ticks > 0) ticks--;
            return;
        }
        if (ticks > 0 && --ticks > 0) return;
        var wave = waves.get(next++);
        ticks = wave.time();
        unspawned -= wave.unspawned();
        advance.accept(wave);
    }

    public int unspawned() { return unspawned; }
    public int currentWave() { return next == 0 ? -1 : waves.get(next - 1).wave(); }
    public int remainingTicks() { return ticks; }
    public boolean complete() { return next >= waves.size() && ticks == 0; }
}
