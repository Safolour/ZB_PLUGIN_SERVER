package zb.pl.map.origin;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Numeric paths and candidate positions exported from the authored encounter. */
final class OriginGeometry {
    private static final Source DATA = read();
    private static final Vec3d ORIGIN_EMPTY_GRID = new Vec3d(304.5, 92, 154.5);

    private record Source(double[][] titanScatter, int[][] death, int[][] eclipse, double[][] candidates,
                          double[][] titanCandidates, double[][][] robotPoints, double[][] slash,
                          double[][] normalBolts, double[][] largeBolts, double[][][] swordSpiral, double[][] swordFall) {}

    private OriginGeometry() {}

    static double[][] scatter() { return DATA.titanScatter; }
    static double[][] slash() { return DATA.slash; }
    static double[][] swordSpiral(int age) { return DATA.swordSpiral()[age % DATA.swordSpiral().length]; }
    static double[][] swordFall() { return DATA.swordFall(); }
    static double[][][] robotPoints() { return DATA.robotPoints; }
    static double[][] lightning(boolean large) { return large ? DATA.largeBolts : DATA.normalBolts; }
    static int[][] rays(boolean eclipse) { return eclipse ? DATA.eclipse : DATA.death; }

    static Optional<Vec3d> destination(ServerWorld world, List<ServerPlayerEntity> active, boolean titan) {
        return chooseDestination(titan, active.stream().map(ServerPlayerEntity::getPos).toList(), at -> {
            var block = BlockPos.ofFloored(at);
            return world.getChunkManager().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                    && !world.getBlockState(block.down()).isOf(Blocks.AIR) && world.getBlockState(block).isOf(Blocks.AIR)
                    && world.getBlockState(block.up()).isOf(Blocks.AIR);
        }, world.getRandom()::nextInt);
    }

    static Optional<Vec3d> chooseDestination(boolean titan, List<Vec3d> active, Predicate<Vec3d> supported,
                                             IntUnaryOperator randomIndex) {
        Predicate<Vec3d> unoccupied = at -> active.stream().noneMatch(player -> player.squaredDistanceTo(at) <= 25);
        var options = new ArrayList<Vec3d>();
        for (var coordinates : titan ? DATA.titanCandidates : DATA.candidates) {
            var position = new Vec3d(coordinates[0], 92, coordinates[1]);
            if (unoccupied.test(position) && supported.test(position)) options.add(position);
        }
        if (!options.isEmpty()) return Optional.of(options.get(randomIndex.applyAsInt(options.size())));
        // Only Origin has an alternate even without a valid grid square, and still respects the five-block check.
        return !titan && unoccupied.test(ORIGIN_EMPTY_GRID) ? Optional.of(ORIGIN_EMPTY_GRID) : Optional.empty();
    }

    private static Source read() {
        try (var stream = Objects.requireNonNull(OriginGeometry.class.getResourceAsStream("/zb_pl/origin_geometry.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Source.class);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot load PL Origin geometry", failure);
        }
    }
}
