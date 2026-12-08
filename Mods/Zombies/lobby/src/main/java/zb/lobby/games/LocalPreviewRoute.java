package zb.lobby.games;

import zb.lib.games.GameDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Routes the opt-in, same-machine PL preview through the existing game directory. */
public final class LocalPreviewRoute implements GameDirectory.JoinGateway {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb-lobby-preview");
    private static final String SERVER_ID = "PL-Preview";
    private static final String HOST = "127.0.0.1";
    private static final long MAX_STATUS_AGE_MILLIS = 10_000;

    private final MinecraftServer server;
    private final GameDirectory directory;
    private final Path statusFile;
    private final int port;

    private LocalPreviewRoute(MinecraftServer server, GameDirectory directory, Path statusFile, int port) {
        this.server = server;
        this.directory = directory;
        this.statusFile = statusFile;
        this.port = port;
    }

    public static LocalPreviewRoute install(MinecraftServer server, GameDirectory directory) {
        Path config = server.getRunDirectory().resolve("data/zb-lobby-preview.properties");
        if (!Files.isRegularFile(config)) return null;
        try (var reader = Files.newBufferedReader(config)) {
            var properties = new Properties();
            properties.load(reader);
            int port = Integer.parseInt(properties.getProperty("port", ""));
            String statusPath = properties.getProperty("status", "").trim();
            if (port < 1 || port > 65535 || port == server.getServerPort() || statusPath.isEmpty()) {
                throw new IllegalArgumentException("Invalid preview room port or status path");
            }
            Path statusFile = server.getRunDirectory().resolve(statusPath).normalize();
            var route = new LocalPreviewRoute(server, directory, statusFile, port);
            directory.setGateway(route);
            route.refresh();
            LOGGER.info("PL preview directory enabled on {}:{}", HOST, port);
            return route;
        } catch (IOException | IllegalArgumentException failure) {
            LOGGER.warn("Could not enable the PL preview route", failure);
            return null;
        }
    }

    public void refresh() {
        var room = readStatus();
        directory.replaceSnapshot(room == null ? List.of() : List.of(room));
    }

    private GameDirectory.RunningServer readStatus() {
        try {
            String[] fields = Files.readString(statusFile).strip().split(" ");
            if (fields.length != 5 || Integer.parseInt(fields[1]) != port) return null;
            long age = System.currentTimeMillis() - Long.parseLong(fields[0]);
            if (age < 0 || age > MAX_STATUS_AGE_MILLIS) return null;
            var phase = GameDirectory.Phase.valueOf(fields[2]);
            return new GameDirectory.RunningServer(SERVER_ID, "lab", Integer.parseInt(fields[3]),
                    Integer.parseInt(fields[4]), phase, phase != GameDirectory.Phase.ENDING);
        } catch (IOException | IllegalArgumentException unavailable) {
            return null;
        }
    }

    @Override
    public CompletionStage<GameDirectory.JoinResult> join(UUID playerId, String serverId) {
        var room = readStatus();
        if (room == null || !SERVER_ID.equals(serverId)) {
            return completed(GameDirectory.JoinResult.NOT_FOUND);
        }
        if (!room.joinable()) return completed(GameDirectory.JoinResult.CLOSED);
        if (room.onlinePlayers() >= room.capacity()) return completed(GameDirectory.JoinResult.FULL);

        var player = server.getPlayerManager().getPlayer(playerId);
        if (player == null) return completed(GameDirectory.JoinResult.UNAVAILABLE);
        player.closeHandledScreen();
        player.networkHandler.sendPacket(new ServerTransferS2CPacket(HOST, port));
        return completed(GameDirectory.JoinResult.ACCEPTED);
    }

    @Override
    public CompletionStage<GameDirectory.JoinResult> rejoin(UUID playerId) {
        return completed(GameDirectory.JoinResult.UNAVAILABLE);
    }

    private static CompletionStage<GameDirectory.JoinResult> completed(GameDirectory.JoinResult result) {
        return CompletableFuture.completedFuture(result);
    }
}
