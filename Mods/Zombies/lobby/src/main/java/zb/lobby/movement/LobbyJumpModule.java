package zb.lobby.movement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

/** Lobby air jumps triggered by the vanilla client's double tap of the jump key. */
public final class LobbyJumpModule {
    private static final int GROUND_TICKS_TO_REARM = 2;
    private static final double EXTRA_JUMP_CHANCE = 0.4;
    private static final double HORIZONTAL_BOOST = 1.4;
    private static final double VERTICAL_SPEED = 0.777;
    private static final int RING_PARTICLES = 24;

    private final Map<UUID, JumpState> states = new HashMap<>();

    public void tick(List<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
                clear(player);
                continue;
            }

            JumpState state = states.computeIfAbsent(player.getUuid(), id -> new JumpState());
            boolean onGround = player.isOnGround();
            state.updateGround(onGround);
            boolean jump = player.getAbilities().flying && state.available && !onGround;
            if (jump) {
                state.available = ThreadLocalRandom.current().nextDouble() < EXTRA_JUMP_CHANCE;
            }
            // The flight toggle is the input. Keep the player out of vanilla flight.
            syncAbilities(player, state.available);
            if (jump) {
                boost(player);
            }
        }
    }

    public void clear(ServerPlayerEntity player) {
        if (states.remove(player.getUuid()) != null && !player.isCreative() && !player.isSpectator()) {
            syncAbilities(player, false);
        }
    }

    private static void syncAbilities(ServerPlayerEntity player, boolean available) {
        var abilities = player.getAbilities();
        if (abilities.allowFlying != available || abilities.flying) {
            abilities.allowFlying = available;
            abilities.flying = false;
            player.sendAbilitiesUpdate();
        }
    }

    private static void boost(ServerPlayerEntity player) {
        var velocity = player.getVelocity();
        player.setVelocity(velocity.x * HORIZONTAL_BOOST, VERTICAL_SPEED, velocity.z * HORIZONTAL_BOOST);
        player.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(player));

        var world = player.getWorld();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        world.playSound(null, x, y, z, SoundEvents.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.PLAYERS, 1.0F, 1.0F);
        for (int point = 0; point < RING_PARTICLES; point++) {
            double angle = point * (2.0 * Math.PI / RING_PARTICLES);
            world.spawnParticles(ParticleTypes.END_ROD, x + Math.cos(angle), y, z + Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    private static final class JumpState {
        private boolean available = true;
        private int groundTicks;

        private void updateGround(boolean onGround) {
            groundTicks = onGround ? Math.min(groundTicks + 1, GROUND_TICKS_TO_REARM) : 0;
            if (groundTicks == GROUND_TICKS_TO_REARM) {
                available = true;
            }
        }
    }
}
