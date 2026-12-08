package zb.lib.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.Properties;
import org.sqlite.JDBC;

public final class ZombiesData {
    public static final String DATABASE = "players.sqlite3";

    private ZombiesData() {}

    public static Path root(Path lobbyDirectory) { return lobbyDirectory.resolve("data/zombies"); }

    public static LobbyDatabase openLobby(Path lobbyDirectory) throws IOException, SQLException {
        var root = Files.createDirectories(root(lobbyDirectory));
        var database = root.resolve(DATABASE);
        var legacy = lobbyDirectory.resolve("data/zb-lobby.sqlite3");
        if (!Files.exists(database) && Files.isRegularFile(legacy)) {
            var copy = Files.createTempDirectory(root, "lobby-migration-").resolve(DATABASE);
            var url = "jdbc:sqlite:" + legacy.toAbsolutePath();
            try {
                try (var connection = new JDBC().connect(url, new Properties());
                     var statement = connection.prepareStatement("VACUUM INTO ?")) {
                    statement.setString(1, copy.toAbsolutePath().toString());
                    statement.execute();
                }
                Files.move(copy, database, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(copy);
                Files.deleteIfExists(copy.getParent());
            }
        }
        return new LobbyDatabase(database);
    }
}
