package zb.lib.instance;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** SQL source of truth for local ports and per-map numbers. */
public final class InstanceRegistry {
    public record Room(InstanceId identity, int port, boolean cheats) {
        public Room(InstanceId identity, int port) { this(identity, port, false); }
    }

    private final String url;
    private final String mapCode;

    public InstanceRegistry(Path database, String mapCode) throws SQLException {
        this.mapCode = RoomName.requireMapCode(mapCode);
        url = "jdbc:sqlite:" + database.toAbsolutePath();
        write(connection -> {
            int version;
            try (var statement = connection.createStatement();
                 var result = statement.executeQuery("PRAGMA user_version")) {
                if (!result.next()) throw new SQLException("Missing SQLite schema version");
                version = result.getInt(1);
            }
            if (version == 3) return null;
            if (version < 0 || version > 2) throw new SQLException("Unsupported room schema " + version);
            try (var statement = connection.createStatement()) {
                if (version < 2) {
                    createRegistry(statement, version);
                }
                statement.executeUpdate("ALTER TABLE room ADD COLUMN cheats INTEGER NOT NULL DEFAULT 0 CHECK(cheats IN (0, 1))");
                statement.executeUpdate("PRAGMA user_version = 3");
            }
            return null;
        });
    }

    private static void createRegistry(java.sql.Statement statement, int version) throws SQLException {
        statement.executeUpdate("""
            CREATE TABLE room (
                map_code TEXT NOT NULL,
                number INTEGER NOT NULL CHECK(number BETWEEN 1 AND 2147483647),
                room_id TEXT NOT NULL UNIQUE,
                port INTEGER NOT NULL UNIQUE CHECK(port BETWEEN 1 AND 65535),
                PRIMARY KEY(map_code, number)
            )
            """);
        statement.executeUpdate("""
            CREATE TABLE free_room_number (
                release_order INTEGER PRIMARY KEY AUTOINCREMENT,
                map_code TEXT NOT NULL,
                number INTEGER NOT NULL CHECK(number BETWEEN 1 AND 2147483647),
                UNIQUE(map_code, number)
            )
            """);
        statement.executeUpdate("CREATE INDEX free_room_by_map ON free_room_number(map_code, release_order)");
        if (version == 1) {
            statement.executeUpdate("INSERT INTO room SELECT 'PL', number, room_id, port FROM pl_room");
            statement.executeUpdate("""
                INSERT INTO free_room_number(release_order, map_code, number)
                SELECT release_order, 'PL', number FROM pl_free_number
                """);
            statement.executeUpdate("DROP TABLE pl_room");
            statement.executeUpdate("DROP TABLE pl_free_number");
        }
    }

    public String mapCode() { return mapCode; }

    public Room allocate(UUID roomId, int port) throws SQLException {
        return allocate(roomId, port, false);
    }

    public Room allocate(UUID roomId, int port, boolean cheats) throws SQLException {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port: " + port);
        return write(connection -> {
            int number;
            try (var statement = connection.prepareStatement("""
                    DELETE FROM free_room_number WHERE release_order = (
                        SELECT release_order FROM free_room_number WHERE map_code = ? ORDER BY release_order DESC LIMIT 1
                    ) RETURNING number
                    """)) {
                statement.setString(1, mapCode);
                try (var result = statement.executeQuery()) { number = result.next() ? result.getInt(1) : 0; }
            }
            if (number == 0) {
                try (var statement = connection.prepareStatement("SELECT COALESCE(MAX(number), 0) + 1 FROM room WHERE map_code = ?")) {
                    statement.setString(1, mapCode);
                    try (var result = statement.executeQuery()) {
                        if (!result.next() || result.getLong(1) > Integer.MAX_VALUE) {
                            throw new SQLException("Room numbers exhausted for " + mapCode);
                        }
                        number = result.getInt(1);
                    }
                }
            }
            try (var statement = connection.prepareStatement("INSERT INTO room(map_code, number, room_id, port, cheats) VALUES (?, ?, ?, ?, ?)")) {
                statement.setString(1, mapCode);
                statement.setInt(2, number);
                statement.setString(3, roomId.toString());
                statement.setInt(4, port);
                statement.setBoolean(5, cheats);
                statement.executeUpdate();
            }
            return new Room(new InstanceId(new RoomName(mapCode, number), roomId), port, cheats);
        });
    }

    public boolean release(InstanceId identity) throws SQLException {
        if (!mapCode.equals(identity.name().mapCode())) return false;
        return write(connection -> {
            try (var statement = connection.prepareStatement("DELETE FROM room WHERE map_code = ? AND number = ? AND room_id = ?")) {
                statement.setString(1, mapCode);
                statement.setInt(2, identity.number());
                statement.setString(3, identity.roomId().toString());
                if (statement.executeUpdate() == 0) return false;
            }
            try (var statement = connection.prepareStatement("INSERT INTO free_room_number(map_code, number) VALUES (?, ?)")) {
                statement.setString(1, mapCode);
                statement.setInt(2, identity.number());
                statement.executeUpdate();
            }
            return true;
        });
    }

    public Optional<Room> find(int number) throws SQLException {
        try (var connection = open();
             var statement = connection.prepareStatement("SELECT number, room_id, port, cheats FROM room WHERE map_code = ? AND number = ?")) {
            statement.setString(1, mapCode);
            statement.setInt(2, number);
            try (var result = statement.executeQuery()) {
                return result.next() ? Optional.of(readRoom(result)) : Optional.empty();
            }
        }
    }

    public List<Room> rooms() throws SQLException {
        try (var connection = open();
             var statement = connection.prepareStatement("SELECT number, room_id, port, cheats FROM room WHERE map_code = ? ORDER BY number")) {
            statement.setString(1, mapCode);
            try (var result = statement.executeQuery()) {
                List<Room> rooms = new ArrayList<>();
                while (result.next()) rooms.add(readRoom(result));
                return List.copyOf(rooms);
            }
        }
    }

    private Room readRoom(ResultSet row) throws SQLException {
        return new Room(new InstanceId(new RoomName(mapCode, row.getInt(1)), UUID.fromString(row.getString(2))), row.getInt(3), row.getBoolean(4));
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 15000");
            return connection;
        } catch (SQLException failure) {
            connection.close();
            throw failure;
        }
    }

    private <T> T write(SqlOperation<T> operation) throws SQLException {
        try (var connection = open(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            try {
                T result = operation.apply(connection);
                transaction.execute("COMMIT");
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    transaction.execute("ROLLBACK");
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T apply(Connection connection) throws SQLException;
    }
}
