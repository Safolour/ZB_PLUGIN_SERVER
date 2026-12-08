package zb.lib.stats;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import zb.lib.storage.LobbyDatabase;

/** Stores one immutable result per match. All queries observe committed results. */
public final class StatisticsModule {
    private static final String TOTALS = """
            WITH totals AS (
              SELECT p.player_uuid, COUNT(*) AS matches, SUM(m.won) AS wins,
                MAX(m.reached_round) AS highest_round, SUM(m.reached_round) AS total_rounds,
                MIN(CASE WHEN m.won = 1 THEN m.duration_ms END) AS fastest_win_ms,
                SUM(m.duration_ms) AS play_time_ms,
                SUM(p.zombie_kills) AS zombie_kills, SUM(p.revives) AS revives,
                SUM(p.knockdowns) AS knockdowns, SUM(p.deaths) AS deaths,
                SUM(p.doors_opened) AS doors_opened, SUM(p.windows_repaired) AS windows_repaired,
                SUM(p.shots) AS shots, SUM(p.hits) AS hits, SUM(p.headshots) AS headshots,
                CAST(SUM(p.hits) * 10000.0 / NULLIF(SUM(p.shots), 0) AS INTEGER) AS hit_rate,
                CAST(SUM(p.headshots) * 10000.0 / NULLIF(SUM(p.hits), 0) AS INTEGER) AS headshot_rate
              FROM settled_match m JOIN match_player p ON m.match_id = p.match_id
              WHERE %s GROUP BY p.player_uuid
            )
            """;

    private final LobbyDatabase database;
    private final Consumer<MatchResult> onCommitted;

    public StatisticsModule(LobbyDatabase database, Consumer<MatchResult> onCommitted) {
        this.database = Objects.requireNonNull(database);
        this.onCommitted = Objects.requireNonNull(onCommitted);
    }

    /** Commits one complete child-server match. Only a new commit triggers a display refresh. */
    public CompletableFuture<WriteResult> recordSettlement(MatchResult match) {
        Objects.requireNonNull(match);
        return database.submit(db -> {
            WriteResult result = write(db, match);
            if (result == WriteResult.INSERTED) {
                onCommitted.accept(match);
            }
            return result;
        });
    }

    /** Reads the most recent append-only settlement position, including writes from other rooms. */
    public CompletableFuture<Long> checkpoint() {
        return database.submit(db -> {
            try (var query = db.createStatement(); var rows = query.executeQuery("SELECT COALESCE(MAX(rowid), 0) FROM settled_match")) {
                return rows.next() ? rows.getLong(1) : 0L;
            }
        });
    }

    /** A null game ID means all games. Missing metrics have no applicable samples. */
    public CompletableFuture<Map<StatMetric, Long>> profile(String gameId, UUID player) {
        validateScope(gameId);
        Objects.requireNonNull(player);
        String scopeFilter = gameId == null ? "p.player_uuid = ?" : "p.player_uuid = ? AND m.game_id = ?";
        return database.submit(db -> {
            try (PreparedStatement query = db.prepareStatement(TOTALS.formatted(scopeFilter) + "SELECT * FROM totals")) {
                query.setString(1, player.toString());
                if (gameId != null) {
                    query.setString(2, gameId);
                }
                try (ResultSet rows = query.executeQuery()) {
                    EnumMap<StatMetric, Long> values = new EnumMap<>(StatMetric.class);
                    if (rows.next()) {
                        for (StatMetric metric : StatMetric.values()) {
                            long value = rows.getLong(metric.column());
                            if (!rows.wasNull()) {
                                values.put(metric, value);
                            }
                        }
                    }
                    return Map.copyOf(values);
                }
            }
        });
    }

    public CompletableFuture<List<RankEntry>> top(String gameId, StatMetric metric, int limit) {
        return top(gameId, null, metric, limit);
    }

    /** With a mode ID, only settlements explicitly tagged with that mode are counted. */
    public CompletableFuture<List<RankEntry>> top(String gameId, String modeId, StatMetric metric, int limit) {
        validateScope(gameId);
        if (modeId != null) {
            MatchResult.requireGameId(gameId);
            MatchResult.requireModeId(modeId);
        }
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Ranking limit must be 1–100");
        }
        String column = metric.column();
        String order = metric == StatMetric.FASTEST_WIN_MS ? "ASC" : "DESC";
        String scope = gameId == null ? "1 = 1" : "m.game_id = ?";
        if (modeId != null) {
            scope += " AND m.mode_id = ?";
        }
        String sql = TOTALS.formatted(scope) + """
                SELECT t.player_uuid, i.player_name, t.%1$s AS value
                FROM totals t JOIN stat_identity i ON t.player_uuid = i.player_uuid
                WHERE t.%1$s IS NOT NULL
                ORDER BY value %2$s, i.player_name COLLATE NOCASE, t.player_uuid
                LIMIT ?
                """.formatted(column, order);
        return database.submit(db -> {
            try (PreparedStatement query = db.prepareStatement(sql)) {
                int limitIndex = 1;
                if (gameId != null) {
                    query.setString(1, gameId);
                    limitIndex++;
                }
                if (modeId != null) {
                    query.setString(limitIndex++, modeId);
                }
                query.setInt(limitIndex, limit);
                try (ResultSet rows = query.executeQuery()) {
                    List<RankEntry> entries = new ArrayList<>();
                    while (rows.next()) {
                        entries.add(new RankEntry(UUID.fromString(rows.getString(1)), rows.getString(2), rows.getLong(3)));
                    }
                    return List.copyOf(entries);
                }
            }
        });
    }

    private static void validateScope(String gameId) {
        if (gameId != null) {
            MatchResult.requireGameId(gameId);
        }
    }

    private static WriteResult write(Connection db, MatchResult match) throws SQLException, IOException {
        String fingerprint = fingerprint(match);
        String id = match.matchId().toString();
        db.setAutoCommit(false);
        try {
            try (PreparedStatement insert = db.prepareStatement("""
                    INSERT INTO settled_match
                      (match_id, game_id, ended_at_ms, won, reached_round, duration_ms, fingerprint, mode_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(match_id) DO NOTHING
                    """)) {
                insert.setString(1, id);
                insert.setString(2, match.gameId());
                insert.setLong(3, match.endedAt().toEpochMilli());
                insert.setBoolean(4, match.won());
                insert.setInt(5, match.reachedRound());
                insert.setLong(6, match.durationMillis());
                insert.setString(7, fingerprint);
                insert.setString(8, match.modeId());
                if (insert.executeUpdate() == 0) {
                    WriteResult result = duplicateStatus(db, id, fingerprint);
                    db.commit();
                    return result;
                }
            }
            try (PreparedStatement result = db.prepareStatement("""
                    INSERT INTO match_player VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """); PreparedStatement identity = db.prepareStatement("""
                    INSERT INTO stat_identity VALUES (?, ?, ?, ?)
                    ON CONFLICT(player_uuid) DO UPDATE SET player_name = excluded.player_name,
                      ended_at_ms = excluded.ended_at_ms, match_id = excluded.match_id
                    WHERE (excluded.ended_at_ms, excluded.match_id) > (stat_identity.ended_at_ms, stat_identity.match_id)
                    """)) {
                for (MatchResult.Player player : match.players()) {
                    result.setString(1, id);
                    result.setString(2, player.uuid().toString());
                    result.setString(3, player.name());
                    result.setLong(4, player.zombieKills());
                    result.setLong(5, player.revives());
                    result.setLong(6, player.knockdowns());
                    result.setLong(7, player.deaths());
                    result.setLong(8, player.doorsOpened());
                    result.setLong(9, player.windowsRepaired());
                    result.setLong(10, player.shots());
                    result.setLong(11, player.hits());
                    result.setLong(12, player.headshots());
                    result.addBatch();
                    identity.setString(1, player.uuid().toString());
                    identity.setString(2, player.name());
                    identity.setLong(3, match.endedAt().toEpochMilli());
                    identity.setString(4, id);
                    identity.addBatch();
                }
                result.executeBatch();
                identity.executeBatch();
            }
            db.commit();
            return WriteResult.INSERTED;
        } catch (SQLException | RuntimeException failure) {
            db.rollback();
            throw failure;
        } finally {
            db.setAutoCommit(true);
        }
    }

    private static WriteResult duplicateStatus(Connection db, String id, String fingerprint) throws SQLException {
        try (PreparedStatement query = db.prepareStatement("SELECT fingerprint FROM settled_match WHERE match_id = ?")) {
            query.setString(1, id);
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Conflicting match disappeared: " + id);
                }
                return rows.getString(1).equals(fingerprint) ? WriteResult.DUPLICATE : WriteResult.CONFLICT;
            }
        }
    }

    private static String fingerprint(MatchResult match) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(bytes)) {
            data.writeInt(match.modeId() == null ? 1 : 2);
            data.writeUTF(match.gameId());
            if (match.modeId() != null) {
                data.writeUTF(match.modeId());
            }
            data.writeLong(match.endedAt().toEpochMilli());
            data.writeBoolean(match.won());
            data.writeInt(match.reachedRound());
            data.writeLong(match.durationMillis());
            data.writeInt(match.players().size());
            for (MatchResult.Player player : match.players()) {
                data.writeUTF(player.uuid().toString());
                data.writeUTF(player.name());
                data.writeLong(player.zombieKills());
                data.writeLong(player.revives());
                data.writeLong(player.knockdowns());
                data.writeLong(player.deaths());
                data.writeLong(player.doorsOpened());
                data.writeLong(player.windowsRepaired());
                data.writeLong(player.shots());
                data.writeLong(player.hits());
                data.writeLong(player.headshots());
            }
        }
        try {
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public enum WriteResult { INSERTED, DUPLICATE, CONFLICT }

    public record RankEntry(UUID playerId, String playerName, long value) {}
}
