package zb.lib.instance;

import java.nio.file.Path;
import java.util.Objects;

/** A linked room and its lobby share this data root and use native client transfers. */
public record RoomConnection(Path dataRoot, String lobbyHost, int lobbyPort) {
    public RoomConnection {
        dataRoot = Objects.requireNonNull(dataRoot).toAbsolutePath().normalize();
        lobbyHost = requireHost(lobbyHost);
        if (lobbyPort < 1 || lobbyPort > 65535) throw new IllegalArgumentException("Invalid lobby port");
    }

    public static String requireHost(String host) {
        if (host == null || !host.matches("[A-Za-z0-9._:-]{1,253}")) {
            throw new IllegalArgumentException("Invalid transfer host");
        }
        return host;
    }
}
