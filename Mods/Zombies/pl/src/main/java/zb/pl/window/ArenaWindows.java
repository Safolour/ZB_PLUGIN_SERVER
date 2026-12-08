package zb.pl.window;

import static zb.pl.presentation.MatchActionBar.Priority.WINDOW;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchActionBar;

/** Owns the repair, breach and drop handling for the windows defined by a map. */
public final class ArenaWindows {
    private static final int REPAIR_TICKS = 20;
    private static final int BREAK_TICKS = 30;
    public record Board(BlockPos position, BlockState state) {
        public Board { position = position.toImmutable(); }
    }

    /** Boards are listed in the order in which enemies remove them and players restore them. */
    public record Site(Vec3d center, Direction inward, Box repairZone, Box breachZone, Box dropZone,
                       Vec3d spawner, Vec3d outside, Vec3d passage, Vec3d playerReturn, Vec3d dropReturn,
                       List<Board> boards) {
        public Site {
            boards = List.copyOf(boards);
            if (!Objects.requireNonNull(inward).getAxis().isHorizontal() || boards.isEmpty()) {
                throw new IllegalArgumentException("Window needs a horizontal entrance and at least one board");
            }
        }
    }

    private final List<Window> windows;
    private final Map<UUID, Integer> repaired = new HashMap<>();
    private final ServerWorld world;
    private final MatchActionBar actionBar;
    private final ToIntFunction<UUID> awardRepair;
    private final Predicate<BlockState> repairableBoard;

    public ArenaWindows(ServerWorld world, List<Site> sites, MatchActionBar actionBar,
                        ToIntFunction<UUID> awardRepair, Predicate<BlockState> repairableBoard) {
        this.world = world;
        this.windows = sites.stream().map(Window::new).toList();
        this.actionBar = actionBar;
        this.awardRepair = awardRepair;
        this.repairableBoard = repairableBoard;
    }

    public List<Window> windows() { return windows; }

    public int repairs(UUID player) { return repaired.getOrDefault(player, 0); }

    public void reset() {
        for (var window : windows) {
            window.resetRepair();
            window.warned.clear();
            window.breakers = 0;
        }
        repaired.clear();
        restoreBoards(true);
    }

    public void restoreAll() { restoreBoards(false); }

    private void restoreBoards(boolean reset) {
        for (Window window : windows) {
            window.breakTicks = 0;
            for (Board board : window.site.boards()) {
                var current = world.getBlockState(board.position());
                if (current != board.state() && (reset || repairableBoard.test(current))) {
                    world.setBlockState(board.position(), board.state(), Block.NOTIFY_ALL);
                }
            }
        }
    }

    /** Returns true when the mob has crossed into the playing area. */
    public boolean route(Window window, MobEntity mob) {
        Vec3d position = mob.getPos();
        if (window.interiorDistance(position) >= 1.25) return true;
        boolean reachesBoards = window.site.breachZone().intersects(mob.getBoundingBox());
        if (reachesBoards) window.breakers++;
        if (window.intact(world) == 0) {
            Vec3d passage = window.site.passage();
            mob.getNavigation().startMovingTo(passage.x, passage.y, passage.z, 1);
            return false;
        }
        mob.setTarget(null);
        // A mob only waits once its body reaches the same zone that counts its board breaking.
        if (reachesBoards) {
            mob.getNavigation().stop();
            Vec3d focus = window.site.center();
            mob.getLookControl().lookAt(focus.x, focus.y + 1.5, focus.z);
        } else {
            Vec3d approach = window.site.outside();
            var navigation = mob.getNavigation();
            if (position.squaredDistanceTo(approach) <= 2.25) {
                // The final path node can finish outside the breach zone. Walk the last step using native physics.
                navigation.stop();
                mob.getMoveControl().moveTo(approach.x, approach.y, approach.z, 1);
            } else if (mob.age % 10 == 0 || navigation.isIdle()) {
                navigation.startMovingTo(approach.x, approach.y, approach.z, 1);
            }
        }
        return false;
    }

    public void tick(List<ServerPlayerEntity> players) {
        for (var window : windows) {
            for (var player : players) {
                if (player.isCreative() || player.isSpectator() || !window.site.breachZone().intersects(player.getBoundingBox())) continue;
                var inward = window.site.playerReturn();
                player.teleport(world, inward.x, inward.y, inward.z, Set.of(), player.getYaw(), player.getPitch(), true);
            }
            breakSlabs(window);
            repair(window, players);
            window.breakers = 0;
        }
    }

    /** Items dropped by a creature still in the window passage are moved to its accessible side. */
    public Vec3d bringDropInside(ItemEntity item) {
        for (var window : windows) {
            if (window.site.dropZone().intersects(item.getBoundingBox())) {
                return window.site.dropReturn();
            }
        }
        return item.getPos();
    }

    private void breakSlabs(Window window) {
        if (window.breakers == 0) {
            window.breakTicks = 0;
            return;
        }
        if (window.intact(world) == 0 || ++window.breakTicks < BREAK_TICKS) return;
        window.breakTicks = 0;
        int boardsLeft = window.breakers;
        for (Board board : window.site.boards()) {
            BlockPos position = board.position();
            if (world.isAir(position)) continue;
            world.breakBlock(position, false);
            sound(window, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.RECORDS, 1);
            if (--boardsLeft == 0) break;
        }
    }

    private void repair(Window window, List<ServerPlayerEntity> players) {
        var zone = window.site.repairZone();
        var nearby = players.stream().filter(p -> !p.isCreative() && !p.isSpectator() && zone.intersects(p.getBoundingBox())).toList();
        var previous = players.stream().filter(p -> p.getUuid().equals(window.repairer)).findFirst().orElse(null);
        boolean intact = window.intact(world) == window.site.boards().size();
        if (previous != null && (intact || window.breakers > 0 || !nearby.contains(previous) || !previous.isSneaking())) {
            if (!intact && window.breakers == 0) previous.sendMessage(Text.translatable("zb.window.5"), false);
            previous = null;
        }
        if (previous == null) window.resetRepair();
        if (intact) return;
        if (window.breakers > 0) {
            window.warned.removeIf(id -> nearby.stream().noneMatch(p -> p.getUuid().equals(id) && p.isSneaking()));
            for (var player : nearby) if (player.isSneaking() && window.warned.add(player.getUuid())) {
                player.sendMessage(Text.translatable("zb.window.6"), false);
            }
            return;
        }
        window.warned.clear();
        for (var player : nearby) if (!player.isSneaking()) actionBar.show(player, WINDOW, Text.translatable("zb.window.1"));
        var repairer = previous == null ? nearby.stream().filter(ServerPlayerEntity::isSneaking)
                .min(Comparator.comparingDouble(p -> p.squaredDistanceTo(window.site.center()))).orElse(null) : previous;
        if (repairer == null) return;
        if (previous == null) {
            window.repairer = repairer.getUuid();
            window.repairTicks = 1;
            repairer.sendMessage(Text.translatable("zb.window.2"), false);
            return;
        }
        actionBar.show(repairer, WINDOW, Text.translatable("zb.window.1"));
        if (window.repairTicks++ < REPAIR_TICKS) return;
        window.repairTicks = 1;
        repairBoard(window, repairer);
    }

    private void repairBoard(Window window, ServerPlayerEntity player) {
        for (Board board : window.site.boards()) {
            BlockPos position = board.position();
            if (!world.isAir(position)) continue;
            world.setBlockState(position, board.state(), Block.NOTIFY_ALL);
            int reward = awardRepair.applyAsInt(player.getUuid());
            repaired.merge(player.getUuid(), 1, Integer::sum);
            Text gold = Text.literal(Integer.toString(reward)).formatted(Formatting.GOLD);
            player.sendMessage(Text.translatable("zb.window.7", gold), false);
            sound(window, SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.RECORDS, 1);
            if (window.intact(world) == window.site.boards().size()) {
                window.resetRepair();
                player.sendMessage(Text.translatable("zb.window.4"), false);
                actionBar.withdraw(player, WINDOW);
                sound(window, SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, SoundCategory.AMBIENT, 2);
            }
            break;
        }
    }

    private void sound(Window w, net.minecraft.sound.SoundEvent sound, SoundCategory channel, float pitch) {
        Vec3d center = w.site.center();
        world.playSound(null, center.x, center.y, center.z, sound, channel, 1, pitch);
    }

    public static final class Window {
        private final Site site;
        private int breakTicks, breakers, repairTicks;
        private UUID repairer;
        private final Set<UUID> warned = new HashSet<>();

        private Window(Site site) { this.site = site; }

        public Vec3d spawner() { return site.spawner(); }

        private double interiorDistance(Vec3d position) {
            return switch (site.inward()) {
                case EAST -> position.x - site.center().x;
                case WEST -> site.center().x - position.x;
                case SOUTH -> position.z - site.center().z;
                case NORTH -> site.center().z - position.z;
                default -> throw new IllegalStateException("Window direction must be horizontal");
            };
        }

        private void resetRepair() {
            repairTicks = 0;
            repairer = null;
        }

        private int intact(ServerWorld world) {
            int count = 0;
            for (Board board : site.boards()) if (!world.isAir(board.position())) count++;
            return count;
        }
    }

}
