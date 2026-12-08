package zb.lobby.games;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.ChunkPos;
import zb.lobby.display.HologramLine;
import zb.lobby.spawn.Season;

/** A vanilla zombie model with transient lobby NPC behavior. */
public final class GameNpcModule {
    private static final int VIEW_RADIUS_SQUARED = 64 * 64;
    private final Map<Season, EntranceZombie> entrances = new EnumMap<>(Season.class);
    private final Map<Season, HologramLine[]> labels = new EnumMap<>(Season.class);
    private final Consumer<ServerPlayerEntity> open;
    private final IntSupplier playerCount;

    public GameNpcModule(Consumer<ServerPlayerEntity> open, IntSupplier playerCount) {
        this.open = open;
        this.playerCount = playerCount;
    }

    public void tick(ServerWorld world) {
        int count = playerCount.getAsInt();
        for (Season season : Season.values()) {
            NpcPoint point = NpcPoint.forSeason(season);
            EntranceZombie existing = entrances.get(season);
            boolean nearby = world.getPlayers().stream().anyMatch(player ->
                    player.squaredDistanceTo(point.x + 0.5, point.y, point.z + 0.5) <= VIEW_RADIUS_SQUARED);
            if (!nearby || !world.isChunkLoaded(ChunkPos.toLong(point.x >> 4, point.z >> 4))) {
                if (existing != null) {
                    existing.discard();
                    entrances.remove(season);
                }
                clearLabels(labels.remove(season));
                continue;
            }
            refreshLabels(world, season, point, count);
            if (existing != null && !existing.isRemoved()) {
                continue;
            }
            EntranceZombie npc = new EntranceZombie(world, open);
            Season.SpawnPoint spawn = season.spawnPoint();
            float yaw = (float) Math.toDegrees(Math.atan2(point.x - spawn.x(), spawn.z() - point.z));
            npc.refreshPositionAndAngles(point.x + 0.5, point.y, point.z + 0.5, yaw, 0);
            npc.setHeadYaw(yaw);
            npc.setBodyYaw(yaw);
            if (world.spawnEntity(npc)) {
                entrances.put(season, npc);
            }
        }
    }

    public void stop() {
        entrances.values().forEach(Entity::discard);
        entrances.clear();
        labels.values().forEach(GameNpcModule::clearLabels);
        labels.clear();
    }

    private void refreshLabels(ServerWorld world, Season season, NpcPoint point, int count) {
        HologramLine[] rows = labels.computeIfAbsent(season, ignored -> new HologramLine[3]);
        Text[] names = {GameMenuModule.original(count > 0 ? "1" : "4", Text.literal("§e§l" + count + "§r")),
                GameMenuModule.original("2"), GameMenuModule.original("3")};
        for (int i = 0; i < rows.length; i++) {
            HologramLine line = rows[i];
            if (line == null || line.isRemoved()) {
                line = new HologramLine(world, point.x + 0.5, point.y + 2 + i * 0.5, point.z + 0.5, names[i]);
                if (world.spawnEntity(line)) {
                    rows[i] = line;
                }
            } else if (!names[i].equals(line.getCustomName())) {
                line.setCustomName(names[i]);
            }
        }
    }

    private static void clearLabels(HologramLine[] rows) {
        if (rows != null) {
            for (HologramLine row : rows) {
                if (row != null) {
                    row.discard();
                }
            }
        }
    }

    private record NpcPoint(int x, int y, int z) {
        static NpcPoint forSeason(Season season) {
            // Autumn uses the orange glazed terracotta pedestal at (803, 101, 654).
            return switch (season) {
                case SPRING -> new NpcPoint(161, 101, 670);
                case SUMMER -> new NpcPoint(482, 103, 668);
                case AUTUMN -> new NpcPoint(803, 102, 654);
                case WINTER -> new NpcPoint(1135, 102, 649);
            };
        }
    }

    private static final class EntranceZombie extends ZombieEntity {
        private final Consumer<ServerPlayerEntity> open;

        EntranceZombie(ServerWorld world, Consumer<ServerPlayerEntity> open) {
            super(EntityType.ZOMBIE, world);
            this.open = open;
            setAiDisabled(true);
            setSilent(true);
            setInvulnerable(true);
            setNoGravity(true);
            setPersistent();
        }

        @Override
        public ActionResult interactMob(PlayerEntity player, Hand hand) {
            if (hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity viewer && !viewer.isSpectator()) {
                open.accept(viewer);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        }

        @Override
        protected boolean isDisallowedInPeaceful() { return false; }

        @Override
        protected boolean burnsInDaylight() { return false; }

        @Override
        protected boolean canConvertInWater() { return false; }

        @Override
        public boolean isPushable() { return false; }

        @Override
        public void pushAwayFrom(Entity entity) {}

        @Override
        public boolean shouldSave() { return false; }
    }
}
