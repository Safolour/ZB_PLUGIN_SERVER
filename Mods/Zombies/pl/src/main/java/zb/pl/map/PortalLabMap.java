package zb.pl.map;

import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.match.MatchLifecycle;
import zb.pl.presentation.MatchActionBar;
import zb.pl.shop.lucky.LuckyChest;
import zb.pl.shop.lucky.LuckyPrizes;
import zb.pl.weapon.WeaponBlocks;
import zb.pl.window.ArenaWindows;

/** Authored PL locations shared by waiting, play and observation. */
public final class PortalLabMap {
    public enum Area { LAB, CORE, UNKNOWN }

    public static final BlockPos ENTRY = new BlockPos(300, 92, 168);
    public static final float ENTRY_YAW = 180;
    public static final MatchLifecycle.Rules MATCH_RULES = new MatchLifecycle.Rules(5, 120, 4, 20, 300, 200);
    private static final Box LAB_AREA = new Box(287, 80, 129, 315, 115, 174);
    private static final Box CORE_AREA = new Box(288, 80, 173, 391, 137, 305);
    private static final BlockPos CORE_DOOR = new BlockPos(299, 92, 171);
    private static final int[] BOARD_ORDER = {1, 2, 0, 4, 5, 3};
    private static final LuckyChest.Site CHEST_SITE = new LuckyChest.Site(
            new Vec3d(307.5, 92, 130), new Vec3d(308, 92, 130.5), Direction.SOUTH,
            new BlockPos(308, 92, 130), new BlockPos(307, 92, 130), "zb.pl.lucky_chest");
    private static final LuckyPrizes LUCKY_POOL = LuckyPrizes.load(PortalLabMap.class, "/zb_pl/lucky_pool.json");
    private final ServerWorld world;

    public PortalLabMap(ServerWorld world) {
        this.world = world;
        world.setSpawnPos(ENTRY, ENTRY_YAW);
    }

    public ArenaWindows windows(MatchActionBar actionBar, ToIntFunction<UUID> reward) {
        var diorite = Blocks.DIORITE_SLAB;
        var stone = Blocks.SMOOTH_STONE_SLAB;
        var polished = Blocks.POLISHED_DIORITE_SLAB;
        return new ArenaWindows(world, List.of(
                window(289, 161, 1, diorite, diorite, stone, stone, diorite, polished),
                window(311, 161, -1, stone, polished, stone, polished, diorite, stone),
                window(289, 139, 1, diorite, stone, stone, stone, diorite, polished),
                window(311, 139, -1, stone, diorite, polished, stone, stone, diorite)),
                actionBar, reward, state -> state.isAir() || state.isOf(Blocks.PALE_OAK_SLAB));
    }

    private static ArenaWindows.Site window(int x, int z, int facing, Block... slabs) {
        var center = new Vec3d(x + 0.5, 93, z + 0.5);
        var inward = center.add(facing, 0, 0);
        double repairX = x + facing;
        double breachX = facing > 0 ? x - 1 : x;
        double dropX = facing > 0 ? x - 6 : x;
        var boards = new ArrayList<ArenaWindows.Board>(BOARD_ORDER.length);
        for (int index : BOARD_ORDER) {
            var position = new BlockPos(x, 94 + index / 3, z + (1 - index % 3) * facing);
            boards.add(new ArenaWindows.Board(position, slabs[index].getDefaultState()));
        }
        return new ArenaWindows.Site(center, facing > 0 ? Direction.EAST : Direction.WEST,
                new Box(repairX, 92, z - 1, repairX + 1, 95, z + 2),
                new Box(breachX, 93, z - 1, breachX + 2, 96, z + 2),
                new Box(dropX, 93, z - 1, dropX + 7, 96, z + 2),
                center.add(-4 * facing, 0, 0), center.add(-1.35 * facing, 0, 0),
                new Vec3d(x + 2.5 * facing, 92, z + 0.5), inward.add(0, -1, 0), inward, boards);
    }

    public LuckyChest luckyChest(MatchEconomy economy, IntSupplier round, Supplier<Month> month,
                                 BooleanSupplier shoppingSale, LuckyChest.Awards awards) {
        return new LuckyChest(world, economy, CHEST_SITE, LuckyChest.STANDARD_RULES, LUCKY_POOL, round, month, shoppingSale, awards);
    }

    public boolean insideWaitingArea(ServerPlayerEntity player) {
        return player.getWorld() == world && LAB_AREA.intersects(player.getBoundingBox());
    }

    public static Area areaAt(Box playerBounds) {
        if (CORE_AREA.intersects(playerBounds)) return Area.CORE;
        if (LAB_AREA.intersects(playerBounds)) return Area.LAB;
        return Area.UNKNOWN;
    }

    public static Vec3d recoverySeat(ServerWorld world, Vec3d position) {
        var belowSeat = BlockPos.ofFloored(position).mutableCopy();
        double seatY = position.y + 1;
        while (belowSeat.getY() >= world.getBottomY()) {
            var block = world.getBlockState(belowSeat);
            if (!WeaponBlocks.penetrable(block)) {
                if (block.isOf(Blocks.LAVA)) seatY -= 0.125;
                return new Vec3d(position.x, seatY, position.z);
            }
            seatY = belowSeat.getY();
            belowSeat.move(0, -1, 0);
        }
        return position;
    }

    public void restoreCoreDoor() {
        var template = world.getStructureTemplateManager().getTemplate(Identifier.of("zb_pl", "closed_core"))
                .orElseThrow(() -> new IllegalStateException("Missing PL core door structure"));
        if (!template.place(world, CORE_DOOR, CORE_DOOR, new StructurePlacementData().setIgnoreEntities(true),
                world.getRandom(), Block.NOTIFY_ALL)) {
            throw new IllegalStateException("Cannot restore the PL core door");
        }
    }

    public void enter(ServerPlayerEntity player) {
        var destination = Vec3d.ofBottomCenter(ENTRY);
        player.teleport(world, destination.x, destination.y, destination.z, Set.of(), ENTRY_YAW, 0, true);
    }
}
