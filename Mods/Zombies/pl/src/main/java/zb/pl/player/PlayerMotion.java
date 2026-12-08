package zb.pl.player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PlayerRotationS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import zb.pl.mixin.PlayerTeleportState;

/** Client and server movement adjustments without replacing vanilla input or physics. */
public final class PlayerMotion {
    private static final Set<PositionFlag> VERTICAL_FLAGS = Set.of(PositionFlag.X, PositionFlag.Y, PositionFlag.Z,
            PositionFlag.Y_ROT, PositionFlag.X_ROT, PositionFlag.DELTA_X, PositionFlag.DELTA_Z);
    private static final Set<PositionFlag> IMPULSE_FLAGS = Set.of(PositionFlag.X, PositionFlag.Y, PositionFlag.Z,
            PositionFlag.Y_ROT, PositionFlag.X_ROT, PositionFlag.DELTA_X, PositionFlag.DELTA_Y, PositionFlag.DELTA_Z);
    private static final Set<PositionFlag> REPEL_Z_FLAGS = Set.of(PositionFlag.X, PositionFlag.Y,
            PositionFlag.X_ROT, PositionFlag.Y_ROT, PositionFlag.DELTA_X, PositionFlag.DELTA_Y);
    private PlayerMotion() {}

    /** Combat lava uses the authored teleport's fall reset before its next-tick impulse. */
    public static Lift lift(ServerPlayerEntity player, double height, boolean resetFall) {
        if (resetFall) moveAndTurn(player, height, 0, 0);
        else player.networkHandler.requestTeleport(new PlayerPosition(new Vec3d(0, height, 0), Vec3d.ZERO, 0, 0), IMPULSE_FLAGS);
        player.fallDistance = 0;
        return new Lift(teleportState(player).zb$teleportId());
    }

    /** Move riders one block with a growing floor using the vanilla relative teleport semantics. */
    public static void stepUp(ServerPlayerEntity player) {
        moveAndTurn(player, 1, 0, 0);
    }

    public static void moveAndTurn(ServerPlayerEntity player, double height, float yaw, float pitch) {
        if (player.teleport(player.getWorld(), 0, height, 0, IMPULSE_FLAGS, yaw, pitch, true) && !player.isGliding()) {
            player.setVelocity(player.getVelocity().multiply(1, 0, 1));
            player.setOnGround(true);
        }
    }

    public static void repelAtZ(ServerPlayerEntity player, double z) {
        if (player.teleport(player.getWorld(), 0, 0, z, REPEL_Z_FLAGS, 0, 0, true) && !player.isGliding()) {
            player.setVelocity(player.getVelocity().multiply(1, 0, 1));
            player.setOnGround(true);
        }
    }

    public record Lift(int id) {
        public boolean superseded(ServerPlayerEntity player) { return teleportState(player).zb$teleportId() != id; }
        public boolean confirmed(ServerPlayerEntity player) { return !superseded(player) && teleportState(player).zb$teleportDestination() == null; }
    }

    private static PlayerTeleportState teleportState(ServerPlayerEntity player) {
        return (PlayerTeleportState) player.networkHandler;
    }

    /** Add to the client's current velocity, which is not the same as its last velocity observed by the server. */
    public static void addImpulse(ServerPlayerEntity player, Vec3d impulse) {
        player.networkHandler.requestTeleport(new PlayerPosition(Vec3d.ZERO, impulse, 0, 0), IMPULSE_FLAGS);
    }

    /** Accumulates the arena's authored launch vectors for delivery on the next combat tick. */
    public static final class Launches {
        private final Map<ServerPlayerEntity, Vec3i> queued = new LinkedHashMap<>();

        /** Vector in fixed-point units of 1/10,000 block per tick, before authored burst rounding. */
        public void enqueue(ServerPlayerEntity player, Vec3i vector) {
            if (!player.hasVehicle()) queued.merge(player, vector, Vec3i::add);
        }

        public void tick() {
            queued.forEach((player, vector) -> {
                if (player.isRemoved() || !player.isAlive() || player.isSpectator() || player.hasVehicle()) return;
                applyLaunch(player, vector);
            });
            clear();
        }

        public void clear() { queued.clear(); }
    }

    /** Set vertical speed while keeping native horizontal movement and view angles. */
    public static void setVerticalSpeed(ServerPlayerEntity player, double speed) {
        player.networkHandler.requestTeleport(new PlayerPosition(Vec3d.ZERO, new Vec3d(0, speed, 0), 0, 0), VERTICAL_FLAGS);
    }

    /** Applies the old launch in units of 1/10,000 block per tick to the client's current motion. */
    public static void applyLaunch(ServerPlayerEntity player, Vec3i vector) {
        Vec3d impulse = launchVelocity(player, vector);
        if (impulse.lengthSquared() > 0) addImpulse(player, impulse);
    }

    /** The lava lift reset the previous vertical speed before applying its authored impulse. */
    public static void applyLiftLaunch(ServerPlayerEntity player, Vec3i vector) {
        var impulse = launchVelocity(player, vector);
        player.networkHandler.requestTeleport(new PlayerPosition(Vec3d.ZERO, impulse, 0, 0), VERTICAL_FLAGS);
    }

    private static Vec3d launchVelocity(ServerPlayerEntity player, Vec3i vector) {
        return AuthoredLaunch.velocity(vector, player.getPos(), player.getEyeHeight(player.getPose()))
                .multiply(1 - player.getAttributeValue(EntityAttributes.EXPLOSION_KNOCKBACK_RESISTANCE));
    }

    /** A camera-only turn must not interrupt an ongoing jump or launch. */
    public static void look(ServerPlayerEntity player, float yaw, float pitch) {
        yaw = MathHelper.wrapDegrees(yaw);
        pitch = Math.clamp(pitch, -90, 90);
        player.setYaw(yaw);
        player.setPitch(pitch);
        player.networkHandler.sendPacket(new PlayerRotationS2CPacket(yaw, pitch));
    }
}
