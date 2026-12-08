package zb.pl.weapon;

import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

/** The shared hitscan allowlist. Maps can extend the tag with ordinary data resources. */
public final class WeaponBlocks {
    public static final TagKey<Block> PENETRABLE = TagKey.of(RegistryKeys.BLOCK, Identifier.of("zb_pl", "gun_penetrable"));

    private WeaponBlocks() {}

    public static boolean penetrable(BlockState state) { return state.isIn(PENETRABLE); }

    static boolean obstructs(ServerWorld world, Vec3d from, Vec3d to) {
        return crossesBlockedCell(from, to, cell -> !world.isChunkLoaded(cell) || !penetrable(world.getBlockState(cell)));
    }

    /** Visits the cells between the authored half-block samples, including any crossed corner. */
    static boolean crossesBlockedCell(Vec3d from, Vec3d to, Predicate<BlockPos> blocksShot) {
        var start = BlockPos.ofFloored(from);
        if (start.equals(BlockPos.ofFloored(to))) return blocksShot.test(start);
        return BlockView.raycast(from, to, blocksShot,
                (test, cell) -> test.test(cell) ? Boolean.TRUE : null, test -> Boolean.FALSE);
    }
}
