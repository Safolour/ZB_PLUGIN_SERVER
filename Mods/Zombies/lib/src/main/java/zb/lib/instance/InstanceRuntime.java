package zb.lib.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;

/** Holds the room against release even if the wrapper that launched Fabric goes away. */
public final class InstanceRuntime implements AutoCloseable {
    static final String ROOT_PROPERTY = "snow.zombies.roomRoot";
    static final String ID_PROPERTY = "snow.zombies.roomId";
    static final String DATABASE = "instances.sqlite";
    private final InstanceId identity;
    static final String LOBBY_HOST_PROPERTY = "zombies.lobby.host";
    static final String LOBBY_PORT_PROPERTY = "zombies.lobby.port";
    private final InstanceLock lock;
    private final RoomConnection connection;
    private final boolean cheats, manualStart, standalone;

    private InstanceRuntime(InstanceId identity, InstanceLock lock, RoomConnection connection,
                            boolean cheats, boolean manualStart, boolean standalone) {
        this.identity = identity;
        this.lock = lock;
        this.connection = connection;
        this.cheats = cheats;
        this.manualStart = manualStart;
        this.standalone = standalone;
    }

    public static RoomName readRoomName(Path gameDirectory) throws IOException {
        return isStandalone(gameDirectory) ? StandaloneRoom.readName(gameDirectory) : RoomName.read(gameDirectory);
    }

    private static boolean isStandalone(Path gameDirectory) {
        return System.getProperty(ROOT_PROPERTY) == null && System.getProperty(ID_PROPERTY) == null
                && Files.isRegularFile(gameDirectory.resolve(StandaloneRoom.MARKER));
    }

    public static InstanceRuntime open(Path gameDirectory, RoomName name) throws IOException, SQLException {
        String rootProperty = System.getProperty(ROOT_PROPERTY);
        String idProperty = System.getProperty(ID_PROPERTY);
        if (isStandalone(gameDirectory)) {
            return openStandalone(gameDirectory.toRealPath(), name);
        }
        if (rootProperty == null || idProperty == null) {
            throw new IllegalStateException("Start " + name.displayName() + " with room.cmd run " + name.number());
        }
        Path root = Path.of(rootProperty).toRealPath();
        InstanceId identity = new InstanceId(name, UUID.fromString(idProperty));
        Path directory = gameDirectory.toRealPath();
        if (!directory.equals(roomDirectory(root, identity.roomId()).toRealPath())) {
            throw new IllegalStateException("Room directory does not match " + identity.serverName());
        }
        InstanceLock lock = InstanceLock.take(directory.resolve(InstanceLock.SERVER));
        try {
            var room = new InstanceRegistry(root.resolve(DATABASE), name.mapCode()).find(name.number());
            if (room.isEmpty() || !room.get().identity().equals(identity)) {
                throw new IllegalStateException("Room reservation is no longer active: " + identity.serverName());
            }
            String lobbyHost = System.getProperty(LOBBY_HOST_PROPERTY);
            String lobbyPort = System.getProperty(LOBBY_PORT_PROPERTY);
            if ((lobbyHost == null) != (lobbyPort == null)) throw new IllegalArgumentException("Incomplete lobby address");
            var connection = lobbyHost == null ? null : new RoomConnection(root, lobbyHost, Integer.parseInt(lobbyPort));
            return new InstanceRuntime(identity, lock, connection, room.get().cheats(), false, false);
        } catch (SQLException | RuntimeException failure) {
            closeAfterFailure(lock, failure);
            throw failure;
        }
    }

    private static InstanceRuntime openStandalone(Path directory, RoomName name) throws IOException, SQLException {
        InstanceLock lock = InstanceLock.take(directory.resolve(InstanceLock.SERVER));
        try {
            var options = StandaloneRoom.Options.read(directory);
            return new InstanceRuntime(StandaloneRoom.identity(directory, name), lock, null, options.cheats(), options.manualStart(), true);
        } catch (IOException | SQLException | RuntimeException failure) {
            closeAfterFailure(lock, failure);
            throw failure;
        }
    }

    private static void closeAfterFailure(InstanceLock lock, Exception failure) {
        try {
            lock.close();
        } catch (IOException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }

    static Path roomDirectory(Path root, UUID roomId) {
        return root.resolve("instances").resolve(roomId.toString());
    }

    public InstanceId identity() { return identity; }
    public RoomConnection connection() { return connection; }
    public boolean cheats() { return cheats; }
    public boolean manualStart() { return manualStart; }
    public boolean standalone() { return standalone; }

    @Override
    public void close() throws IOException { lock.close(); }
}
