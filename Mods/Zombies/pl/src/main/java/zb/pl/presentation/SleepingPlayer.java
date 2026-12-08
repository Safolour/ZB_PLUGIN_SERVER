package zb.pl.presentation;

import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.lib.mixin.PlayerListEntries;

/** Sends a vanilla sleeping player with the downed person's skin. The hitbox is a separate server entity. */
public final class SleepingPlayer {
    private static final double VIEW_DISTANCE_SQUARED = 48 * 48;
    private final ServerWorld world;
    private final Doll doll;
    private final Set<ServerPlayerEntity> viewers = new HashSet<>();
    private Vec3d anchor;
    private float yaw;

    public SleepingPlayer(ServerWorld world, ServerPlayerEntity victim, Vec3d anchor, float yaw) {
        this.world = world;
        doll = new Doll(world, victim, skinProfile(victim.getGameProfile()));
        this.anchor = anchor;
        this.yaw = yaw;
    }

    static GameProfile skinProfile(GameProfile source) {
        var id = UUID.randomUUID();
        // Vanilla selects the default skin from the UUID hash when there is no texture property.
        long difference = Integer.toUnsignedLong(id.hashCode() ^ source.getId().hashCode());
        var alias = new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() ^ difference);
        var copy = new GameProfile(alias, source.getName());
        copy.getProperties().putAll(source.getProperties());
        return copy;
    }

    public void sync(List<ServerPlayerEntity> online) {
        var near = new HashSet<ServerPlayerEntity>();
        for (var viewer : online) {
            if (viewer.getWorld() == world && viewer.squaredDistanceTo(anchor) <= VIEW_DISTANCE_SQUARED) near.add(viewer);
        }
        for (var old : Set.copyOf(viewers)) {
            if (!near.contains(old)) {
                hide(old);
                viewers.remove(old);
            }
        }
        for (var viewer : near) if (viewers.add(viewer)) show(viewer);
    }

    public void move(Vec3d newAnchor, float newYaw) {
        discard();
        anchor = newAnchor;
        yaw = newYaw;
    }

    public void discard() {
        viewers.forEach(this::hide);
        viewers.clear();
    }

    private void show(ServerPlayerEntity viewer) {
        var uuid = doll.getUuid();
        var info = new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.ADD_PLAYER,
                PlayerListS2CPacket.Action.UPDATE_LISTED), List.of());
        ((PlayerListEntries) info).zombies$setEntries(List.of(new PlayerListS2CPacket.Entry(uuid, doll.getGameProfile(),
                false, 0, GameMode.ADVENTURE, null, true, 0, null)));
        viewer.networkHandler.sendPacket(info);
        viewer.networkHandler.sendPacket(new EntitySpawnS2CPacket(doll.getId(), uuid, anchor.x, anchor.y, anchor.z,
                0, yaw, EntityType.PLAYER, 0, Vec3d.ZERO, yaw));
        viewer.networkHandler.sendPacket(new EntityTrackerUpdateS2CPacket(doll.getId(), doll.getDataTracker().getChangedEntries()));
    }

    private void hide(ServerPlayerEntity viewer) {
        if (viewer.isDisconnected()) return;
        viewer.networkHandler.sendPacket(new EntitiesDestroyS2CPacket(doll.getId()));
        viewer.networkHandler.sendPacket(new PlayerRemoveS2CPacket(List.of(doll.getUuid())));
    }

    private static final class Doll extends ServerPlayerEntity {
        private Doll(ServerWorld world, ServerPlayerEntity victim, GameProfile skin) {
            super(world.getServer(), world, skin, victim.getClientOptions());
            getDataTracker().set(PLAYER_MODEL_PARTS, (byte) victim.getClientOptions().playerModelParts());
            setPose(EntityPose.SLEEPING);
        }
    }
}
