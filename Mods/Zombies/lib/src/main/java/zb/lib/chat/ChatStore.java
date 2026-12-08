package zb.lib.chat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import zb.lib.storage.LobbyDatabase;

final class ChatStore {
    static final int HISTORY = 1000;
    enum Setting { FIRST, SECOND, PREFIX_COLOR, PREFIX_FORMAT, BODY_COLOR, BODY_FORMAT }

    record Profile(String first, String second, String prefixColor, String prefixFormat, String bodyColor, String bodyFormat) {}
    record Line(long id, int serverNumber, String author, String body, Profile profile, String replyAuthor, String replyBody) {}

    private final LobbyDatabase db;

    ChatStore(LobbyDatabase db) { this.db = db; }

    CompletableFuture<Long> latest() {
        return db.submit(connection -> {
            try (var query = connection.createStatement(); var rows = query.executeQuery("SELECT COALESCE(MAX(id), 0) FROM chat_message")) {
                return rows.next() ? rows.getLong(1) : 0L;
            }
        });
    }

    CompletableFuture<List<Line>> readAfter(long seen) {
        return db.submit(connection -> {
            try (var query = connection.prepareStatement("SELECT * FROM chat_message WHERE id > ? ORDER BY id LIMIT " + HISTORY)) {
                query.setLong(1, seen);
                var result = new ArrayList<Line>();
                try (var rows = query.executeQuery()) {
                    while (rows.next()) result.add(line(rows));
                }
                return List.copyOf(result);
            }
        });
    }

    CompletableFuture<Line> find(long id) {
        return db.submit(connection -> {
            try (var query = connection.prepareStatement("SELECT * FROM chat_message WHERE id = ?")) {
                query.setLong(1, id);
                try (var rows = query.executeQuery()) { return rows.next() ? line(rows) : null; }
            }
        });
    }

    CompletableFuture<Void> publish(UUID player, int serverNumber, String author, String body, Line reply) {
        return db.submit(connection -> {
            Profile profile = profile(connection, player);
            try (var insert = connection.prepareStatement("""
                    INSERT INTO chat_message(server_number,author,body,first_prefix,second_prefix,prefix_color,
                        prefix_format,body_color,body_format,reply_author,reply_body) VALUES (?,?,?,?,?,?,?,?,?,?,?) RETURNING id
                    """)) {
                insert.setInt(1, serverNumber);
                insert.setString(2, author);
                insert.setString(3, body);
                insert.setString(4, profile.first);
                insert.setString(5, profile.second);
                insert.setString(6, profile.prefixColor);
                insert.setString(7, profile.prefixFormat);
                insert.setString(8, profile.bodyColor);
                insert.setString(9, profile.bodyFormat);
                insert.setString(10, reply == null ? null : reply.author);
                insert.setString(11, reply == null ? null : reply.body);
                long id;
                try (var row = insert.executeQuery()) {
                    if (!row.next()) throw new SQLException("Chat insert returned no ID");
                    id = row.getLong(1);
                }
                try (var prune = connection.prepareStatement("DELETE FROM chat_message WHERE id <= ?")) {
                    prune.setLong(1, id - HISTORY);
                    prune.executeUpdate();
                }
            }
            return null;
        });
    }

    CompletableFuture<Profile> settings(UUID player) { return db.submit(connection -> profile(connection, player)); }

    CompletableFuture<Void> set(UUID player, Setting setting, String value) {
        return db.submit(connection -> {
            try (var change = connection.prepareStatement("""
                    INSERT INTO chat_setting VALUES (?, ?, ?) ON CONFLICT(player_uuid, setting) DO UPDATE SET value = excluded.value
                    """)) {
                change.setString(1, player.toString());
                change.setString(2, setting.name());
                change.setString(3, value);
                change.executeUpdate();
            }
            return null;
        });
    }

    CompletableFuture<Void> clearPrefixes(UUID player) {
        return db.submit(connection -> {
            try (var change = connection.prepareStatement("DELETE FROM chat_setting WHERE player_uuid = ? AND setting IN ('FIRST','SECOND')")) {
                change.setString(1, player.toString());
                change.executeUpdate();
            }
            return null;
        });
    }

    private static Profile profile(Connection db, UUID player) throws SQLException {
        var values = new EnumMap<Setting, String>(Setting.class);
        try (var query = db.prepareStatement("SELECT setting, value FROM chat_setting WHERE player_uuid = ?")) {
            query.setString(1, player.toString());
            try (var rows = query.executeQuery()) {
                while (rows.next()) values.put(Setting.valueOf(rows.getString(1)), rows.getString(2));
            }
        }
        return new Profile(values.getOrDefault(Setting.FIRST, ""), values.getOrDefault(Setting.SECOND, ""),
                values.getOrDefault(Setting.PREFIX_COLOR, ""), values.getOrDefault(Setting.PREFIX_FORMAT, ""),
                values.getOrDefault(Setting.BODY_COLOR, ""), values.getOrDefault(Setting.BODY_FORMAT, ""));
    }

    private static Line line(ResultSet row) throws SQLException {
        return new Line(row.getLong("id"), row.getInt("server_number"), row.getString("author"), row.getString("body"),
                new Profile(row.getString("first_prefix"), row.getString("second_prefix"), row.getString("prefix_color"),
                        row.getString("prefix_format"), row.getString("body_color"), row.getString("body_format")),
                row.getString("reply_author"), row.getString("reply_body"));
    }
}
