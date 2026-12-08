package zb.pl.map;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

/** Places the sections of the original PL map that serve as terrain templates. */
public final class ArenaTerrain {
    private static final BlockPos FLOOR = new BlockPos(286, 90, 129);
    private static final Vec3i FLOOR_SIZE = new Vec3i(29, 3, 45);
    private final ServerWorld world;
    private final Map<Section, StructureTemplate> sections = new HashMap<>();

    public ArenaTerrain(ServerWorld world) { this.world = world; }

    public void floor(int sourceHeight) {
        copy(FLOOR.withY(sourceHeight), FLOOR_SIZE, FLOOR);
    }

    public void floorFromAdjacentArena(int sourceHeight) {
        copy(FLOOR.withY(sourceHeight).add(48, 0, 0), FLOOR_SIZE, FLOOR);
    }

    public void authoredFloor(int sourceHeight) {
        copyAuthored(FLOOR.withY(sourceHeight), FLOOR_SIZE, FLOOR);
    }

    public void authoredFloorFromAdjacentArena(int sourceHeight) {
        copyAuthored(FLOOR.withY(sourceHeight).add(48, 0, 0), FLOOR_SIZE, FLOOR);
    }

    public void copyAuthored(BlockPos source, Vec3i size, BlockPos destination) {
        place(source, size, destination, true);
    }

    public void copy(BlockPos source, Vec3i size, BlockPos destination) {
        place(source, size, destination, false);
    }

    private void place(BlockPos source, Vec3i size, BlockPos destination, boolean authoredShape) {
        var template = sections.computeIfAbsent(new Section(source, size), section -> {
            var captured = new StructureTemplate();
            captured.saveFromWorld(world, section.start(), section.size(), false, List.of());
            return captured;
        });
        var placement = new StructurePlacementData().setIgnoreEntities(true);
        int flags = Block.NOTIFY_LISTENERS;
        if (authoredShape) {
            // Skip StructureTemplate's extra post-process pass for old clone-based layouts.
            placement.setUpdateNeighbors(true);
            flags |= Block.FORCE_STATE;
        }
        if (!template.place(world, destination, destination, placement, world.getRandom(), flags)) {
            throw new IllegalStateException("Could not place PL map section from " + source + " at " + destination);
        }
    }

    private record Section(BlockPos start, Vec3i size) {}
}
