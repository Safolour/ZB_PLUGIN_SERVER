package zb.lobby.spawn;

import java.time.Month;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SpawnModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("ZB Lobby");
    private Season activeSeason;

    public void updateSeason(MinecraftServer server, Month month) {
        Season next = Season.fromMonth(month);
        if (next == activeSeason) {
            return;
        }

        ServerWorld world = server.getOverworld();
        Season.SpawnPoint point = next.spawnPoint();
        world.setSpawnPos(new BlockPos(point.x(), point.y(), point.z()), point.yaw());
        activeSeason = next;
        LOGGER.info("Active lobby: {} ({}, {}, {})", next, point.x(), point.y(), point.z());
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            teleport(server, player);
        }
    }

    public boolean teleport(MinecraftServer server, ServerPlayerEntity player) {
        if (activeSeason == null) {
            return false;
        }
        Season.SpawnPoint point = activeSeason.spawnPoint();
        return player.teleport(server.getOverworld(), point.x() + 0.5, point.y(), point.z() + 0.5,
                Set.of(), point.yaw(), point.pitch(), true);
    }

    public void reset() {
        activeSeason = null;
    }
}
