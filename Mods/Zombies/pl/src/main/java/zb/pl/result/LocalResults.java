package zb.pl.result;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/** Per-room SQLite results. Neither player interactions nor the tick loop access the database. */
public final class LocalResults {
    public enum Write { INSERTED, DUPLICATE, CONFLICT }
    private final String url;

    public LocalResults(Path file) throws SQLException {
        url = "jdbc:sqlite:" + file.toAbsolutePath();
        try (var connection = open(); var sql = connection.createStatement()) {
            sql.execute("BEGIN IMMEDIATE");
            try (var version = sql.executeQuery("PRAGMA user_version")) {
                if (!version.next() || version.getInt(1) > 1) throw new SQLException("Unsupported PL result schema");
            }
            sql.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pl_match (
                    match_id TEXT PRIMARY KEY, ended_at_ms INTEGER NOT NULL, won INTEGER NOT NULL,
                    round INTEGER NOT NULL, duration_ms INTEGER NOT NULL
                )
                """);
            sql.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pl_match_player (
                    match_id TEXT NOT NULL REFERENCES pl_match(match_id), uuid TEXT NOT NULL, name TEXT NOT NULL,
                    kills INTEGER NOT NULL, revives INTEGER NOT NULL, knockdowns INTEGER NOT NULL, deaths INTEGER NOT NULL,
                    doors INTEGER NOT NULL, windows INTEGER NOT NULL, shots INTEGER NOT NULL, hits INTEGER NOT NULL,
                    headshots INTEGER NOT NULL, PRIMARY KEY(match_id, uuid)
                )
                """);
            sql.executeUpdate("PRAGMA user_version = 1");
            sql.execute("COMMIT");
        }
    }

    public Write save(CompletedMatch match) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("INSERT INTO pl_match VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING")) {
                String id = match.matchId().toString();
                insert.setString(1, id);
                insert.setLong(2, match.endedAt().toEpochMilli());
                insert.setBoolean(3, match.won());
                insert.setInt(4, match.reachedRound());
                insert.setLong(5, match.durationMillis());
                if (insert.executeUpdate() == 0) {
                    var existing = find(connection, match.matchId()).orElseThrow();
                    connection.commit();
                    return existing.equals(match) ? Write.DUPLICATE : Write.CONFLICT;
                }
                try (var players = connection.prepareStatement("INSERT INTO pl_match_player VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (var player : match.players()) {
                        players.setString(1, id);
                        players.setString(2, player.uuid().toString());
                        players.setString(3, player.name());
                        players.setInt(4, player.kills());
                        players.setInt(5, player.revives());
                        players.setInt(6, player.knockdowns());
                        players.setInt(7, player.deaths());
                        players.setInt(8, player.doors());
                        players.setInt(9, player.windows());
                        players.setInt(10, player.shots());
                        players.setInt(11, player.hits());
                        players.setInt(12, player.headshots());
                        players.addBatch();
                    }
                    players.executeBatch();
                }
                connection.commit();
                return Write.INSERTED;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    error.addSuppressed(rollback);
                }
                throw error;
            }
        }
    }

    public Optional<CompletedMatch> find(UUID id) throws SQLException {
        try (var connection = open()) { return find(connection, id); }
    }

    private Optional<CompletedMatch> find(Connection connection, UUID id) throws SQLException {
        try (var query = connection.prepareStatement("SELECT * FROM pl_match WHERE match_id = ?")) {
            query.setString(1, id.toString());
            try (var match = query.executeQuery()) {
                if (!match.next()) return Optional.empty();
                try (var playerQuery = connection.prepareStatement("SELECT * FROM pl_match_player WHERE match_id = ?")) {
                    playerQuery.setString(1, id.toString());
                    try (var rows = playerQuery.executeQuery()) {
                        var players = new ArrayList<CompletedMatch.Player>();
                        while (rows.next()) players.add(new CompletedMatch.Player(UUID.fromString(rows.getString("uuid")), rows.getString("name"),
                                rows.getInt("kills"), rows.getInt("revives"), rows.getInt("knockdowns"), rows.getInt("deaths"),
                                rows.getInt("doors"), rows.getInt("windows"), rows.getInt("shots"), rows.getInt("hits"), rows.getInt("headshots")));
                        return Optional.of(new CompletedMatch(id, Instant.ofEpochMilli(match.getLong("ended_at_ms")),
                                match.getBoolean("won"), match.getInt("round"), match.getLong("duration_ms"), players));
                    }
                }
            }
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (var sql = connection.createStatement()) {
            sql.execute("PRAGMA busy_timeout = 5000");
            sql.execute("PRAGMA foreign_keys = ON");
            return connection;
        } catch (SQLException error) {
            connection.close();
            throw error;
        }
    }
}
