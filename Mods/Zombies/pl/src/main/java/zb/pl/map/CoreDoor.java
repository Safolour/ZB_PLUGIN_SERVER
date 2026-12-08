package zb.pl.map;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.mixin.InteractionBounds;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.NameMarker;

/** The original core door, its two faces and its bomb-driven costs. */
public final class CoreDoor {
    private static final String TAG = "zb.pl.core_door";
    private static final int LOCKED = Integer.MAX_VALUE;
    private static final int HALF_PRICE = 1_073_741_824;
    private final ServerWorld world;
    private final PortalLabMap map;
    private final MatchEconomy economy;
    private final Set<Entity> parts = new HashSet<>();
    private final Set<Entity> hitboxes = new HashSet<>();
    private final Map<UUID, Integer> opened = new HashMap<>();
    private int price = LOCKED;
    private boolean open, sealed;

    public CoreDoor(ServerWorld world, PortalLabMap map, MatchEconomy economy) {
        this.world = world;
        this.map = map;
        this.economy = economy;
    }

    public void start() {
        opened.clear();
        close(LOCKED);
    }

    public void reset() {
        stop();
        opened.clear();
        open = false;
        price = LOCKED;
        map.restoreCoreDoor();
    }

    public void restore() { close(price); }
    public void restoreLocked() { close(LOCKED); }
    public boolean isOpen() { return open; }
    public boolean isSealed() { return sealed; }
    public boolean openedThisMatch() { return !opened.isEmpty(); }

    public void seal() {
        stop();
        map.restoreCoreDoor();
        open = false;
        sealed = true;
    }

    public void firstBomb() { close(HALF_PRICE); }
    public void secondBomb() { close(0); }
    public int openedBy(UUID player) { return opened.getOrDefault(player, 0); }
    public boolean owns(Entity entity) { return hitboxes.contains(entity); }

    public void use(ServerPlayerEntity player) {
        if (hitboxes.isEmpty()) return;
        if (!economy.spend(player.getUuid(), price)) {
            player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
            player.sendMessage(Text.translatable("zb.door.tellraw.1"), false);
            return;
        }
        opened.merge(player.getUuid(), 1, Integer::sum);
        open = true;
        for (var pos : BlockPos.iterate(299, 92, 171, 301, 95, 172)) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        }
        boolean fromCore = player.getZ() > 172;
        var name = Text.literal(player.getGameProfile().getName());
        var destination = Text.translatable("zb.door.area." + (fromCore ? "core_lab" : "lab_core"))
                .formatted(fromCore ? Formatting.GREEN : Formatting.RED, Formatting.BOLD);
        var announcement = name.append(Text.translatable("zb.door.open.area", destination));
        world.getPlayers().forEach(watcher -> {
            watcher.sendMessage(announcement, false);
            MatchNotices.title(watcher, Text.empty(), announcement, 0, 100, 0);
        });
        stop();
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    private void stop() {
        sealed = false;
        parts.forEach(Entity::discard);
        parts.clear();
        hitboxes.clear();
    }

    private void close(int cost) {
        stop();
        map.restoreCoreDoor();
        price = cost;
        open = false;
        for (int x = 299; x <= 301; x++) {
            var hitbox = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
            if (hitbox == null) throw new IllegalStateException("Cannot create PL core door interaction");
            hitbox.refreshPositionAndAngles(x + 0.5, 92, 171.5, 0, 0);
            ((InteractionBounds) hitbox).zb$width(2);
            ((InteractionBounds) hitbox).zb$height(5);
            add(hitbox);
            hitboxes.add(hitbox);
        }
        var gold = Text.literal(String.format(Locale.US, "%,d", price)).formatted(Formatting.GOLD).append(Text.translatable("zb.door.gold"));
        label(95.4, 170.5, Text.translatable("zb.door.area.lab_core").formatted(Formatting.RED));
        label(95.1, 170.5, gold);
        label(95, 173.5, Text.translatable("zb.door.area.core_lab").formatted(Formatting.GREEN));
        label(94.7, 173.5, gold);
    }

    private void label(double y, double z, Text text) {
        add(NameMarker.create(world, new Vec3d(300.5, y, z), TAG, text));
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }
}
