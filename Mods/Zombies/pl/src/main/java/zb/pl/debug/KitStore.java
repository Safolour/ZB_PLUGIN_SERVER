package zb.pl.debug;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** SQL persistence for per-player PL admin kits. */
public final class KitStore {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private final Path database;

    public KitStore(Path database) throws IOException, SQLException {
        this.database = database.toAbsolutePath().normalize();
        Files.createDirectories(this.database.getParent());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + this.database);
             var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS player_kit (player_uuid TEXT NOT NULL, kit_name TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY (player_uuid, kit_name))");
        }
    }

    public static String requireName(String name) {
        if (name == null || !NAME.matcher(name).matches()) throw new IllegalArgumentException("Kit names must contain 1-32 letters, digits, underscores or hyphens");
        return name;
    }

    public void save(UUID player, String name, String payload) throws SQLException {
        requireName(name);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("INSERT INTO player_kit(player_uuid, kit_name, payload) VALUES (?, ?, ?) ON CONFLICT(player_uuid, kit_name) DO UPDATE SET payload = excluded.payload")) {
            statement.setString(1, player.toString());
            statement.setString(2, name);
            statement.setString(3, payload);
            statement.executeUpdate();
        }
    }

    public String load(UUID player, String name) throws SQLException {
        requireName(name);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("SELECT payload FROM player_kit WHERE player_uuid = ? AND kit_name = ?")) {
            statement.setString(1, player.toString());
            statement.setString(2, name);
            try (var rows = statement.executeQuery()) { return rows.next() ? rows.getString(1) : null; }
        }
    }

    public List<String> list(UUID player) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("SELECT kit_name FROM player_kit WHERE player_uuid = ? ORDER BY kit_name")) {
            statement.setString(1, player.toString());
            try (var rows = statement.executeQuery()) {
                var names = new ArrayList<String>();
                while (rows.next()) names.add(rows.getString(1));
                return List.copyOf(names);
            }
        }
    }

    public boolean rename(UUID player, String oldName, String newName) throws SQLException {
        requireName(oldName); requireName(newName);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("UPDATE player_kit SET kit_name = ? WHERE player_uuid = ? AND kit_name = ? AND NOT EXISTS (SELECT 1 FROM player_kit WHERE player_uuid = ? AND kit_name = ?)")) {
            statement.setString(1, newName); statement.setString(2, player.toString()); statement.setString(3, oldName);
            statement.setString(4, player.toString()); statement.setString(5, newName);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean delete(UUID player, String name) throws SQLException {
        requireName(name);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("DELETE FROM player_kit WHERE player_uuid = ? AND kit_name = ?")) {
            statement.setString(1, player.toString()); statement.setString(2, name);
            return statement.executeUpdate() == 1;
        }
    }
}
