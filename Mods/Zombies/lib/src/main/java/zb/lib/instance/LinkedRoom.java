package zb.lib.instance;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.Executors;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lib.games.GameDirectory;

/** PL and future map mods adapt their lifecycle to this shared connection. */
public final class LinkedRoom implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("zombies-rooms");
    private final InstanceRuntime room;
    private final Path directory;
    private final java.util.concurrent.ExecutorService writer = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("zombies-room-status").factory());
    private boolean writeFailed;

    public LinkedRoom(InstanceRuntime room, Path directory) {
        if (room.connection() == null) throw new IllegalArgumentException("Room is not linked");
        this.room = room;
        this.directory = directory;
    }

    public void publish(GameDirectory.Phase phase, int online, int capacity) {
        var status = new RoomStatus(room.identity().roomId(), phase, online, capacity, Instant.now());
        writer.execute(() -> {
            try {
                status.publish(directory);
                writeFailed = false;
            } catch (IOException failure) {
                if (!writeFailed) LOG.warn("Cannot publish room status", failure);
                writeFailed = true;
            }
        });
    }

    public void returnToLobby(ServerPlayerEntity player) {
        RoomConnection connection = room.connection();
        player.closeHandledScreen();
        player.networkHandler.sendPacket(new ServerTransferS2CPacket(connection.lobbyHost(), connection.lobbyPort()));
    }

    @Override public void close() {
        writer.close();
        try { RoomStatus.remove(directory); }
        catch (IOException failure) { LOG.warn("Cannot clear room status", failure); }
    }
}
