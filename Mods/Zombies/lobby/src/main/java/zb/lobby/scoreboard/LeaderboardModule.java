package zb.lobby.scoreboard;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lobby.display.HologramLine;
import zb.lib.stats.MatchResult;
import zb.lib.stats.StatisticsModule;
import zb.lib.stats.StatisticsModule.RankEntry;

/** Displays the original in-world ranks and owns their right-click chat selector. */
public final class LeaderboardModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb_lobby/leaderboard");
    private static final int LIMIT = 10;
    private static final int RANGE_SQUARED = 64 * 64;
    private final MinecraftServer server;
    private final StatisticsModule statistics;
    private final List<Board> boards;
    private final Map<UUID, Draft> drafts = new HashMap<>();

    public LeaderboardModule(MinecraftServer server, StatisticsModule statistics) {
        this.server = server;
        this.statistics = statistics;
        boards = List.of(
                new Board(172, 100, 657, LeaderboardSelection.Type.TOTAL),
                new Board(172, 100, 663, LeaderboardSelection.Type.FASTEST),
                new Board(490, 102, 657, LeaderboardSelection.Type.TOTAL),
                new Board(490, 102, 663, LeaderboardSelection.Type.FASTEST),
                // The autumn boards stand on the plank floor, whose top is Y=101.
                new Board(809, 101, 657, LeaderboardSelection.Type.TOTAL),
                new Board(809, 101, 663, LeaderboardSelection.Type.FASTEST),
                new Board(1133, 101, 672, LeaderboardSelection.Type.TOTAL),
                new Board(1136, 101, 669, LeaderboardSelection.Type.FASTEST));
    }

    public void tick(ServerWorld world) {
        boards.forEach(board -> board.tick(world));
        drafts.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            return player == null || !entry.getValue().board.canChoose(player);
        });
    }

    public void refreshSettlements() { boards.forEach(board -> board.dirty = true); }

    public void settlementChanged(MatchResult match) {
        for (Board board : boards) {
            LeaderboardSelection current = board.selection;
            String modeId = current.mode().id();
            if (current.map().gameId.equals(match.gameId()) && (modeId == null || modeId.equals(match.modeId()))) {
                board.dirty = true;
            }
        }
    }

    public int choose(ServerPlayerEntity player, String token, String action) {
        Draft draft = drafts.get(player.getUuid());
        if (draft == null || !draft.token.equals(token) || !draft.board.canChoose(player)) {
            return 0;
        }
        if (action.equals("load")) {
            drafts.remove(player.getUuid());
            draft.board.apply(draft.selection);
            announce(player, draft.selection);
            return 1;
        }
        LeaderboardSelection selection = draft.selection.choose(action);
        if (selection == null) {
            return 0;
        }
        showMenu(player, draft.board, selection);
        return 1;
    }

    public void disconnect(UUID playerId) { drafts.remove(playerId); }

    public void stop() {
        drafts.clear();
        boards.forEach(Board::clear);
    }

    private void showMenu(ServerPlayerEntity player, Board board, LeaderboardSelection selection) {
        String token = UUID.randomUUID().toString();
        drafts.put(player.getUuid(), new Draft(board, selection, token));
        selection.menu(token).forEach(player::sendMessage);
    }

    private static void announce(ServerPlayerEntity player, LeaderboardSelection selection) {
        Text map = selection.mapText();
        Text mode = selection.modeText(Formatting.AQUA);
        Text type = selection.typeText(Formatting.AQUA);
        player.sendMessage(LeaderboardSelection.text("3", map, mode, type));
        for (ServerPlayerEntity other : player.getWorld().getPlayers()) {
            if (other != player) {
                other.sendMessage(LeaderboardSelection.text("4", player.getDisplayName(), map, mode, type));
            }
        }
    }

    private record Draft(Board board, LeaderboardSelection selection, String token) {}

    private final class Board {
        private final BlockPos point;
        private final double x;
        private final double z;
        private final HologramLine[] lines = new HologramLine[LIMIT + 4];
        private LeaderboardSelection selection;
        private LeaderboardSelection displayedSelection;
        private List<RankEntry> results = List.of();
        private BoardTarget target;
        private boolean dirty = true;
        private boolean animateNextResult;
        private int revision;

        private Board(int x, int y, int z, LeaderboardSelection.Type type) {
            this.point = new BlockPos(x, y, z);
            this.x = x + 0.5;
            this.z = z + 0.5;
            var map = LeaderboardSelection.RankMap.LAB;
            this.selection = new LeaderboardSelection(map, map.defaultMode(), type);
            this.displayedSelection = selection;
        }

        private void tick(ServerWorld world) {
            if (!world.isChunkLoaded(ChunkPos.toLong(point)) || world.getPlayers().stream().noneMatch(player ->
                    player.squaredDistanceTo(x, point.getY(), z) <= RANGE_SQUARED)) {
                if (target != null) {
                    clear();
                }
                return;
            }
            if (target == null || target.isRemoved()) {
                target = new BoardTarget(world, this);
                world.spawnEntity(target);
            }
            render(world, false);
            if (dirty) {
                query();
            }
        }

        private boolean canChoose(ServerPlayerEntity player) {
            return target != null && !target.isRemoved() && player.getWorld() == target.getWorld()
                    && !player.isSpectator() && player.squaredDistanceTo(x, point.getY(), z) <= 8 * 8;
        }

        private void apply(LeaderboardSelection next) {
            selection = next;
            animateNextResult = true;
            query();
        }

        private void query() {
            dirty = false;
            int requested = ++revision;
            LeaderboardSelection requestedSelection = selection;
            statistics.top(requestedSelection.map().gameId, requestedSelection.mode().id(), requestedSelection.type().metric, LIMIT)
                    .whenComplete((rows, error) -> server.execute(() -> {
                        if (requested != revision || target == null || target.isRemoved()) {
                            return;
                        }
                        if (error != null) {
                            LOGGER.error("Could not refresh lobby leaderboard", error);
                            return;
                        }
                        boolean rise = animateNextResult || !displayedSelection.equals(requestedSelection) || !results.equals(rows);
                        animateNextResult = false;
                        displayedSelection = requestedSelection;
                        results = rows;
                        render((ServerWorld) target.getWorld(), rise);
                    }));
        }

        private void render(ServerWorld world, boolean rise) {
            line(world, 0, displayedSelection.mapText(), 5, 1.625, rise);
            line(world, 1, displayedSelection.typeText(Formatting.GRAY), 4.625, 1.25, rise);
            for (int i = 0; i < LIMIT; i++) {
                RankEntry result = i < results.size() ? results.get(i) : null;
                Text value = result == null ? displayedSelection.valueLine(i + 1, null, 0)
                        : displayedSelection.valueLine(i + 1, result.playerName(), result.value());
                line(world, i + 2, value, 4.25 - i * 0.375, 0.875, rise);
            }
            line(world, LIMIT + 2, LeaderboardSelection.text("0"), 0.5, 0.5, false);
            line(world, LIMIT + 3, displayedSelection.modeText(Formatting.GREEN), 0.125, 0.125, false);
        }

        private void line(ServerWorld world, int index, Text text, double height, double origin, boolean rise) {
            if (rise) {
                removeLine(index);
            }
            HologramLine label = lines[index];
            if (label == null || label.isRemoved()) {
                double baseY = point.getY();
                label = new HologramLine(world, x, baseY + (rise ? origin : height), z, text);
                if (world.spawnEntity(label)) {
                    lines[index] = label;
                    if (rise && origin != height) {
                        // The client interpolates from the spawn position to the final rank position.
                        label.teleport(world, x, baseY + height, z, Set.of(), 0, 0, true);
                    }
                }
            } else if (!Objects.equals(label.getCustomName(), text)) {
                label.setCustomName(text);
            }
        }

        private void removeLine(int index) {
            if (lines[index] != null) {
                lines[index].discard();
                lines[index] = null;
            }
        }

        private void clear() {
            revision++;
            dirty = true;
            animateNextResult = false;
            if (target != null) {
                target.discard();
                target = null;
            }
            for (int index = 0; index < lines.length; index++) {
                removeLine(index);
            }
        }
    }

    private final class BoardTarget extends InteractionEntity {
        private final Board board;

        private BoardTarget(ServerWorld world, Board board) {
            super(EntityType.INTERACTION, world);
            this.board = board;
            var shape = NbtWriteView.create(ErrorReporter.EMPTY, world.getRegistryManager());
            shape.putFloat("width", 2);
            shape.putFloat("height", 4);
            readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), shape.getNbt()));
            refreshPositionAndAngles(board.x, board.point.getY(), board.z, 0, 0);
        }

        @Override
        public ActionResult interact(PlayerEntity player, Hand hand) {
            if (hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity viewer && board.canChoose(viewer)) {
                showMenu(viewer, board, board.selection);
                return ActionResult.CONSUME;
            }
            return ActionResult.PASS;
        }

        @Override
        public boolean shouldSave() { return false; }
    }
}
