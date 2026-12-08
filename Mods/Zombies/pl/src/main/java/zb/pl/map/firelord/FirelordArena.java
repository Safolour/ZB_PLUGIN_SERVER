package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.map.ArenaTerrain;

/** Floor templates and candidate landings shared by the Firelord's travel attacks. */
final class FirelordArena {
    enum EclipseStation {
        PORTAL(131, 142, 164, 3), CORE(159, 170, 138, 1), MIDDLE(143, 158, 150, 2);

        final int minZ, maxZ, targetLabel;
        final Vec3d aim;

        EclipseStation(int minZ, int maxZ, int aimZ, int targetLabel) {
            this.minZ = minZ;
            this.maxZ = maxZ;
            this.targetLabel = targetLabel;
            aim = new Vec3d(300, 110, aimZ);
        }

        EclipseStation next() {
            return switch (this) {
                case PORTAL -> CORE;
                case CORE -> MIDDLE;
                case MIDDLE -> PORTAL;
            };
        }
    }

    private static final Set<Block> LANDING_FLOOR = Set.of(Blocks.DIORITE, Blocks.CALCITE, Blocks.CRYING_OBSIDIAN,
            Blocks.OBSIDIAN, Blocks.SOUL_SOIL, Blocks.PALE_MOSS_BLOCK, Blocks.CRACKED_NETHER_BRICKS,
            Blocks.SMOOTH_BASALT, Blocks.TUFF);
    static final Vec3d PORTAL = new Vec3d(299.5, 101, 126.5);
    static final Vec3d PLATFORM = new Vec3d(300.5, 101, 131.5);
    private static final Box BOUNDS = new Box(286, 90, 129, 315, 116, 174);
    private final ServerWorld world;
    private final ArenaTerrain terrain;

    FirelordArena(ServerWorld world, ArenaTerrain terrain) {
        this.world = world;
        this.terrain = terrain;
    }

    static boolean inArena(ServerPlayerEntity player) { return BOUNDS.intersects(player.getBoundingBox()); }

    void openingFloor() { terrain.authoredFloorFromAdjacentArena(141); }
    void neutralizedFloor() { terrain.authoredFloorFromAdjacentArena(146); }
    void escapeFloor() { terrain.authoredFloorFromAdjacentArena(151); }
    void finishedFloor() { terrain.floor(120); }

    Vec3d landing(Vec3d from, List<ServerPlayerEntity> active) {
        return landing(from, active, 131, from == null ? 170 : 150);
    }

    Vec3d eclipseLanding(EclipseStation station, List<ServerPlayerEntity> active) {
        return landing(null, active, station.minZ, station.maxZ);
    }

    private Vec3d landing(Vec3d from, List<ServerPlayerEntity> active, int minZ, int maxZ) {
        var candidates = new ArrayList<Vec3d>();
        for (int x = 289; x <= 311; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                var feet = new BlockPos(x, 92, z);
                var pos = Vec3d.ofBottomCenter(feet);
                if (from != null && pos.squaredDistanceTo(from) >= 256) continue;
                if (!world.isChunkLoaded(feet) || !LANDING_FLOOR.contains(world.getBlockState(feet.down()).getBlock())
                        || !freeForArrival(pos.add(0, 1, 0))) continue;
                if (active.stream().anyMatch(player -> player.squaredDistanceTo(pos) <= 25)) continue;
                candidates.add(pos.add(0, 1, 0));
            }
        }
        return candidates.isEmpty() ? null : candidates.get(world.getRandom().nextInt(candidates.size()));
    }

    boolean freeForArrival(Vec3d position) {
        var head = BlockPos.ofFloored(position);
        return world.getBlockState(head).isOf(Blocks.AIR) && world.getBlockState(head.down()).isOf(Blocks.AIR);
    }
}
