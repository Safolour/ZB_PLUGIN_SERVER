package zb.lib.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.UUID;

/** Persists the identity of one standalone server directory under its server lock. */
final class StandaloneRoom {
    static final String MARKER = "zombies-standalone.txt";

    static RoomName readName(Path directory) throws IOException {
        String roomName = readProperties(directory).getProperty("room-name");
        return roomName == null ? RoomName.read(directory) : RoomName.parse(roomName);
    }

    private static Properties readProperties(Path directory) throws IOException {
        var values = new Properties();
        try (var reader = Files.newBufferedReader(directory.resolve(MARKER))) { values.load(reader); }
        return values;
    }

    record Options(boolean cheats, boolean manualStart) {
        static Options read(Path directory) throws IOException {
            Properties values = readProperties(directory);
            return new Options(flag(values, "cheats"), flag(values, "manual-start"));
        }

        private static boolean flag(Properties values, String key) {
            return switch (values.getProperty(key, "false")) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new IllegalArgumentException("Expected true or false for " + key);
            };
        }
    }

    private static final Path DATABASE = Path.of("data", "zb_pl", "standalone-room.sqlite");

    private StandaloneRoom() {}

    static InstanceId identity(Path directory, RoomName name) throws IOException, SQLException {
        Path database = directory.resolve(DATABASE);
        Files.createDirectories(database.getParent());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement()) {
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS standalone_room (
                    slot INTEGER PRIMARY KEY CHECK(slot = 1),
                    room_id TEXT NOT NULL
                )
                """);
            try (var rows = statement.executeQuery("SELECT room_id FROM standalone_room WHERE slot = 1")) {
                if (rows.next()) return new InstanceId(name, UUID.fromString(rows.getString(1)));
            }
            UUID roomId = UUID.randomUUID();
            try (var insert = connection.prepareStatement("INSERT INTO standalone_room VALUES (1, ?)")) {
                insert.setString(1, roomId.toString());
                insert.executeUpdate();
            }
            return new InstanceId(name, roomId);
        }
    }
}
