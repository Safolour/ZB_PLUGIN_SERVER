package zb.pl.map.guardian;

import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** The two rising tides between R30's later combat phases. */
final class LavaTransition {
    private static final int WARNING_TICKS = 100;
    private static final int[] RISE_LEVELS = {7, 5, 3, 1, 0};
    private final GuardianTerrain arena;
    private final int stage;
    private final Rise firstRise;
    private final Rise secondRise;
    private final RiseEffects effects;
    private List<BlockPos> previous = List.of();
    private List<BlockPos> next = List.of();

    LavaTransition(GuardianTerrain arena, int stage, RiseEffects effects) {
        this.arena = arena;
        this.stage = stage;
        this.effects = effects;
        firstRise = firstRise(stage);
        secondRise = secondRise(stage);
    }

    /** Elapsed time includes the five-second lead-in after the instability warning. */
    void tick(int elapsed, List<ServerPlayerEntity> active) {
        if (elapsed < WARNING_TICKS) return;
        if (elapsed < secondRise.start()) rise(firstRise, elapsed, active);
        else rise(secondRise, elapsed, active);
    }

    int duration() { return secondRise.retireAt() + (stage == 2 ? 260 : 300); }

    private void rise(Rise wave, int tick, List<ServerPlayerEntity> active) {
        if (tick == wave.start()) {
            if (!wave.shifted()) effects.warn().run();
            previous = arena.platformSnapshot();
            next = arena.selectRisingPlatforms(wave.baseHeight(), wave.shifted(), wave.playerDraws(), active);
            arena.buildRisingLayer(next, 0);
            if (wave.shifted()) effects.warn().run();
        } else if (tick == wave.start() + 20) {
            arena.buildRisingLayer(next, 1);
            arena.liftRisingRiders(next, 1, active);
        } else if (tick == wave.lastLiftAt()) {
            arena.buildRisingLayer(next, 2);
            arena.liftRisingRiders(next, 2, active);
        }
        for (int layer = 0; layer < 2; layer++) {
            int step = tick - wave.fillAt() - layer * 10;
            if (step < 0 || step > 8 || step % 2 != 0) continue;
            int height = wave.baseHeight() + 1 + layer;
            if (wave.baseHeight() == 83 && layer == 0 && step == 8) height++;
            arena.replaceLavaSlice(283, 317, height, RISE_LEVELS[step / 2], step == 0);
        }
        if (tick == wave.fillAt()) effects.lavaSound().run();
        if (tick == wave.retireAt()) {
            effects.expireDowned().run();
            arena.finishRise(previous, next);
            if (!wave.shifted()) effects.spawnBlazes().run();
        }
    }

    static Rise firstRise(int stage) {
        return stage == 2 ? new Rise(WARNING_TICKS, 83, 6, 80, false) : new Rise(WARNING_TICKS, 87, 4, 60, false);
    }

    static Rise secondRise(int stage) {
        int start = firstRise(stage).retireAt() + 300;
        return stage == 2 ? new Rise(start, 85, 5, 80, true) : new Rise(start, 89, 3, 60, true);
    }

    record Rise(int start, int baseHeight, int playerDraws, int secondLift, boolean shifted) {
        int lastLiftAt() { return start + secondLift; }
        int fillAt() { return lastLiftAt() + 100; }
        int retireAt() { return fillAt() + 18; }
    }

    record RiseEffects(Runnable warn, Runnable lavaSound, Runnable expireDowned, Runnable spawnBlazes) {}
}
