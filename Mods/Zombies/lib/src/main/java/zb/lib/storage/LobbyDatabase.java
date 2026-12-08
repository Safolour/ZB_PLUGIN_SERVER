package zb.lib.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.sqlite.JDBC;

/** The lobby owns one JDBC connection, used only on its database thread. */
public final class LobbyDatabase implements AutoCloseable {
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ZB Lobby SQL");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;
    private boolean closed;

    public LobbyDatabase(Path file) {
        try {
            submit(ignored -> {
                Files.createDirectories(file.toAbsolutePath().getParent());
                connection = new JDBC().connect("jdbc:sqlite:" + file.toAbsolutePath(), new Properties());
                migrate(connection);
                return null;
            }).join();
        } catch (RuntimeException failure) {
            try {
                close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    public synchronized <T> CompletableFuture<T> submit(SqlWork<T> work) {
        if (closed) {
            return CompletableFuture.failedFuture(new IllegalStateException("Lobby database is closed"));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.run(connection);
            } catch (SQLException | IOException failure) {
                throw new java.util.concurrent.CompletionException(failure);
            }
        }, worker);
    }

    @Override
    public void close() {
        CompletableFuture<Void> finish;
        synchronized (this) {
            if (closed) {
                return;
            }
            finish = submit(db -> {
                if (db != null) {
                    db.close();
                }
                return null;
            });
            closed = true;
            worker.shutdown();
        }
        finish.join();
    }

    private static void migrate(Connection db) throws SQLException {
        try (Statement statement = db.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("BEGIN IMMEDIATE");
            try {
                int version;
                try (ResultSet result = statement.executeQuery("PRAGMA user_version")) {
                    version = result.getInt(1);
                }
                if (version < 0 || version > 3) throw new SQLException("Unsupported lobby schema version: " + version);
                if (version == 0) createV1(statement);
                if (version < 2) {
                    statement.executeUpdate("ALTER TABLE settled_match ADD COLUMN mode_id TEXT");
                    statement.executeUpdate("CREATE INDEX match_by_game_mode ON settled_match(game_id, mode_id)");
                }
                if (version < 3) {
                    createNetworkTables(statement);
                    statement.execute("PRAGMA user_version = 3");
                }
                statement.execute("COMMIT");
            } catch (SQLException failure) {
                try { statement.execute("ROLLBACK"); }
                catch (SQLException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
        }
    }

    private static void createNetworkTables(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE TABLE network_player (
                  origin TEXT NOT NULL, server_name TEXT NOT NULL, player_uuid TEXT NOT NULL,
                  player_name TEXT NOT NULL, refreshed_at INTEGER NOT NULL, joined_at INTEGER NOT NULL,
                  PRIMARY KEY (origin, player_uuid)
                ) STRICT
                """);
        statement.executeUpdate("CREATE INDEX network_player_lease ON network_player(refreshed_at)");
        statement.executeUpdate("""
                CREATE TABLE chat_setting (
                  player_uuid TEXT NOT NULL, setting TEXT NOT NULL, value TEXT NOT NULL,
                  PRIMARY KEY (player_uuid, setting)
                ) STRICT
                """);
        statement.executeUpdate("""
                CREATE TABLE chat_message (
                  id INTEGER PRIMARY KEY AUTOINCREMENT, server_number INTEGER NOT NULL, author TEXT NOT NULL,
                  body TEXT NOT NULL, first_prefix TEXT NOT NULL, second_prefix TEXT NOT NULL,
                  prefix_color TEXT NOT NULL, prefix_format TEXT NOT NULL, body_color TEXT NOT NULL,
                  body_format TEXT NOT NULL, reply_author TEXT, reply_body TEXT
                ) STRICT
                """);
    }

    private static void createV1(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE TABLE player_settings (
                  player_uuid TEXT NOT NULL,
                  setting TEXT NOT NULL,
                  value TEXT NOT NULL,
                  PRIMARY KEY (player_uuid, setting)
                ) STRICT
                """);
        statement.executeUpdate("""
                CREATE TABLE settled_match (
                  match_id TEXT PRIMARY KEY,
                  game_id TEXT NOT NULL,
                  ended_at_ms INTEGER NOT NULL,
                  won INTEGER NOT NULL CHECK (won IN (0, 1)),
                  reached_round INTEGER NOT NULL CHECK (reached_round >= 0),
                  duration_ms INTEGER NOT NULL CHECK (duration_ms > 0),
                  fingerprint TEXT NOT NULL
                ) STRICT
                """);
        statement.executeUpdate("""
                CREATE TABLE match_player (
                  match_id TEXT NOT NULL REFERENCES settled_match(match_id),
                  player_uuid TEXT NOT NULL,
                  player_name TEXT NOT NULL,
                  zombie_kills INTEGER NOT NULL,
                  revives INTEGER NOT NULL,
                  knockdowns INTEGER NOT NULL,
                  deaths INTEGER NOT NULL,
                  doors_opened INTEGER NOT NULL,
                  windows_repaired INTEGER NOT NULL,
                  shots INTEGER NOT NULL,
                  hits INTEGER NOT NULL,
                  headshots INTEGER NOT NULL,
                  PRIMARY KEY (match_id, player_uuid)
                ) STRICT
                """);
        statement.executeUpdate("CREATE INDEX match_by_game ON settled_match(game_id, match_id)");
        statement.executeUpdate("CREATE INDEX result_by_player ON match_player(player_uuid, match_id)");
        statement.executeUpdate("""
                CREATE TABLE stat_identity (
                  player_uuid TEXT PRIMARY KEY,
                  player_name TEXT NOT NULL,
                  ended_at_ms INTEGER NOT NULL,
                  match_id TEXT NOT NULL REFERENCES settled_match(match_id)
                ) STRICT
                """);
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException, IOException;
    }
}
