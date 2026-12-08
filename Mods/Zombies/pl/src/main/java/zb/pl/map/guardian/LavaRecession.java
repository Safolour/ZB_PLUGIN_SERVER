package zb.pl.map.guardian;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** Both receding tides, from the platform warning until the last outgoing platform melts. */
final class LavaRecession {
    private static final int[] LEVELS = {1, 3, 5, 7, -1};
    private final GuardianTerrain terrain;
    private final RecedingGuardians guardians;
    private final Effects effects;
    private final int stage;
    private List<BlockPos> outgoing = List.of(), secondBatchOutgoing = List.of();
    private int nextBattleAt = Integer.MAX_VALUE;
    private boolean melting;

    LavaRecession(GuardianTerrain terrain, RecedingGuardians guardians, int stage, Effects effects) {
        this.terrain = terrain;
        this.guardians = guardians;
        this.stage = stage;
        this.effects = effects;
    }

    boolean tick(int elapsed, List<ServerPlayerEntity> active) {
        if (elapsed == nextBattleAt) return true;
        if (melting && outgoing.stream().noneMatch(terrain::hasPlatform)) {
            guardians.finishMeltdown();
            melting = false;
            nextBattleAt = elapsed + 100;
        }
        guardians.tick(active, outgoing);
        switch (elapsed) {
            case 100 -> {
                outgoing = terrain.platformSnapshot();
                effects.warn().run();
                terrain.buildFallingPlatforms(stage == 0 ? 89 : 85, true, 4, true, active);
                effects.lavaSound().run();
                if (stage == 1) effects.blazes().accept(3);
            }
            case 120 -> { if (stage == 1) guardians.summonHovering(stage); }
            case 200 -> {
                if (stage == 0) {
                    effects.blazes().accept(5);
                    guardians.summonHovering(stage);
                }
            }
            case 340 -> {
                if (stage == 0) {
                    guardians.summonMeltdown(stage);
                    guardians.hoverHeight(92);
                    melting = true;
                }
            }
            case 420 -> {
                secondBatchOutgoing = terrain.platformSnapshot();
                terrain.platforms(terrain.buildFallingPlatforms(stage == 0 ? 87 : 83, false, stage == 0 ? 3 : 5, false, active));
                effects.lavaSound().run();
                effects.warn().run();
                if (stage == 1) {
                    effects.blazes().accept(3);
                    effects.twilight().run();
                }
            }
            case 438 -> { if (stage == 1) guardians.hoverHeight(88); }
            case 440 -> {
                outgoing = secondBatchOutgoing;
                effects.lowerWarning().run();
            }
            case 540 -> guardians.hoverHeight(stage == 0 ? 90 : 86);
            case 560 -> {
                if (stage == 1) {
                    guardians.summonMeltdown(stage);
                    melting = true;
                }
            }
            default -> { }
        }
        recessionLayers(elapsed);
        if (elapsed == 110 || elapsed == 120 || elapsed == 430 || elapsed == 440) effects.lowerDowned().run();
        return false;
    }

    private void recessionLayers(int tick) {
        int high = stage == 0 ? 91 : 87;
        for (int layer = 0; layer < 4; layer++) {
            int start = layer < 2 ? 102 + layer * 10 : 422 + (layer - 2) * 10;
            int step = tick - start;
            if (step < 0 || step > 8 || step % 2 != 0) continue;
            int x = stage == 0 ? layer < 2 ? 288 : 287 : 283;
            terrain.replaceLavaSlice(x, 600 - x, high - layer, LEVELS[step / 2], false);
        }
    }

    record Effects(Runnable warn, Runnable lavaSound, IntConsumer blazes, Runnable twilight,
                   Runnable lowerWarning, Runnable lowerDowned) { }
}
