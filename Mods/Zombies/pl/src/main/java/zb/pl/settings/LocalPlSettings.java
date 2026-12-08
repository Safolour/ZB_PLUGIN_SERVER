package zb.pl.settings;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import zb.pl.settings.PlPreferences.Detail;
import zb.pl.settings.PlPreferences.Preference;

/** SQLite room settings. The match thread only uses committed session snapshots. */
public final class LocalPlSettings implements PlSettings.Store {
    private final String url;

    public LocalPlSettings(Path file) throws SQLException {
        url = "jdbc:sqlite:" + file.toAbsolutePath();
        try (var connection = open(); var sql = connection.createStatement()) {
            sql.execute("BEGIN IMMEDIATE");
            try (var version = sql.executeQuery("PRAGMA user_version")) {
                if (!version.next() || version.getInt(1) > 1) throw new SQLException("Unsupported PL settings schema");
            }
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pl_player_settings (
                        uuid TEXT PRIMARY KEY,
                        night_vision INTEGER NOT NULL CHECK (night_vision BETWEEN 0 AND 1),
                        weapon_particles INTEGER NOT NULL CHECK (weapon_particles BETWEEN 0 AND 2),
                        other_particles INTEGER NOT NULL CHECK (other_particles BETWEEN 0 AND 2)
                    )
                    """);
            sql.executeUpdate("PRAGMA user_version = 1");
            sql.execute("COMMIT");
        }
    }

    @Override public PlPreferences load(UUID player) throws SQLException {
        try (var connection = open()) { return load(connection, player); }
    }

    @Override public PlPreferences set(UUID player, Preference preference, int value) throws SQLException {
        try (var connection = open(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            try {
                var changed = load(connection, player).change(preference, value);
                try (var query = connection.prepareStatement("""
                        INSERT INTO pl_player_settings VALUES (?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET night_vision=excluded.night_vision,
                            weapon_particles=excluded.weapon_particles, other_particles=excluded.other_particles
                        """)) {
                    query.setString(1, player.toString());
                    query.setBoolean(2, changed.nightVision());
                    query.setInt(3, changed.weaponParticles().ordinal());
                    query.setInt(4, changed.otherParticles().ordinal());
                    query.executeUpdate();
                }
                transaction.execute("COMMIT");
                return changed;
            } catch (SQLException failure) {
                try { transaction.execute("ROLLBACK"); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
    }

    private static PlPreferences load(Connection connection, UUID player) throws SQLException {
        try (var query = connection.prepareStatement("SELECT night_vision, weapon_particles, other_particles FROM pl_player_settings WHERE uuid = ?")) {
            query.setString(1, player.toString());
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return PlPreferences.DEFAULT;
                return new PlPreferences(rows.getBoolean(1), Detail.decode(rows.getInt(2)), Detail.decode(rows.getInt(3)));
            }
        }
    }

    private Connection open() throws SQLException {
        var connection = DriverManager.getConnection(url);
        try (var sql = connection.createStatement()) {
            sql.execute("PRAGMA busy_timeout = 5000");
        } catch (SQLException failure) {
            try { connection.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
        return connection;
    }
}
