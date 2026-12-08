package zb.pl.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.pl.match.MatchLifecycle;

/** Publishes the preview room on this host and sends players back to its lobby. */
public final class LocalPreviewLink {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb-pl-preview");
    private static final String HOST = "127.0.0.1";
    private final int lobbyPort;
    private Path statusFile;
    private Path stagingFile;
    private boolean writeFailed;

    public LocalPreviewLink() {
        String port = System.getProperty("zb.pl.previewLobbyPort");
        lobbyPort = port == null ? 0 : Integer.parseInt(port);
        if (port != null && (lobbyPort < 1 || lobbyPort > 65535)) {
            throw new IllegalArgumentException("Invalid PL preview lobby port");
        }
    }

    public boolean enabled() {
        return lobbyPort != 0;
    }

    public void start(MinecraftServer server) {
        if (!enabled()) return;
        if (lobbyPort == server.getServerPort()) {
            throw new IllegalStateException("PL preview and lobby ports must differ");
        }
        statusFile = server.getRunDirectory().resolve("data/zb_pl/preview.status");
        stagingFile = statusFile.resolveSibling("preview.status.tmp");
    }

    public void publish(MinecraftServer server, MatchLifecycle.Phase phase, int waitingCapacity) {
        if (statusFile == null) return;
        String directoryPhase = switch (phase) {
            case WAITING -> "WAITING";
            case RUNNING -> "PLAYING";
            case FINISHING -> "ENDING";
        };
        int capacity = server.getPlayerManager().getMaxPlayerCount();
        if (phase == MatchLifecycle.Phase.WAITING) capacity = Math.min(capacity, waitingCapacity);
        int count = Math.min(server.getPlayerManager().getCurrentPlayerCount(), capacity);
        String snapshot = System.currentTimeMillis() + " " + server.getServerPort() + " "
                + directoryPhase + " " + count + " " + capacity + "\n";
        try {
            Files.writeString(stagingFile, snapshot);
            Files.move(stagingFile, statusFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            writeFailed = false;
        } catch (IOException failure) {
            if (!writeFailed) LOGGER.warn("Could not publish PL preview status", failure);
            writeFailed = true;
        }
    }

    public void stop() {
        if (statusFile == null) return;
        try {
            Files.deleteIfExists(statusFile);
            Files.deleteIfExists(stagingFile);
        } catch (IOException failure) {
            LOGGER.warn("Could not remove PL preview status", failure);
        } finally {
            statusFile = null;
            stagingFile = null;
        }
    }

    public void returnToLobby(ServerPlayerEntity player) {
        if (enabled()) {
            player.closeHandledScreen();
            player.networkHandler.sendPacket(new ServerTransferS2CPacket(HOST, lobbyPort));
        } else {
            player.networkHandler.disconnect(Text.translatable("disconnect.disconnected"));
        }
    }
}
