package zb.lib.tab;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import zb.lib.storage.LobbyDatabase;

public final class PresenceStore {
    private static final long LEASE_MILLIS = 10_000;
    public record Online(UUID id, String name, String serverName, long joinedAt) {}

    private final LobbyDatabase database;
    private final String origin = UUID.randomUUID().toString();

    public PresenceStore(LobbyDatabase database) { this.database = database; }

    public CompletableFuture<Map<UUID, Online>> refresh(Map<UUID, Online> local, long now) {
        return database.submit(db -> {
            try (var tx = db.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                try (var remove = db.prepareStatement("DELETE FROM network_player WHERE origin = ? OR refreshed_at < ?");
                     var insert = db.prepareStatement("INSERT INTO network_player VALUES (?, ?, ?, ?, ?, ?)")) {
                    remove.setString(1, origin);
                    remove.setLong(2, now - LEASE_MILLIS);
                    remove.executeUpdate();
                    for (var player : local.values()) {
                        insert.setString(1, origin);
                        insert.setString(2, player.serverName());
                        insert.setString(3, player.id().toString());
                        insert.setString(4, player.name());
                        insert.setLong(5, now);
                        insert.setLong(6, player.joinedAt());
                        insert.addBatch();
                    }
                    insert.executeBatch();
                    tx.execute("COMMIT");
                } catch (java.sql.SQLException failure) {
                    try { tx.execute("ROLLBACK"); } catch (java.sql.SQLException rollback) { failure.addSuppressed(rollback); }
                    throw failure;
                }
            }
            var remote = new HashMap<UUID, Online>();
            try (var query = db.prepareStatement("SELECT * FROM network_player WHERE origin <> ? AND refreshed_at >= ? ORDER BY joined_at DESC, origin")) {
                query.setString(1, origin);
                query.setLong(2, now - LEASE_MILLIS);
                try (var rows = query.executeQuery()) {
                    while (rows.next()) {
                        UUID id = UUID.fromString(rows.getString("player_uuid"));
                        var entry = new Online(id, rows.getString("player_name"), rows.getString("server_name"), rows.getLong("joined_at"));
                        remote.putIfAbsent(id, entry);
                    }
                }
            }
            return Map.copyOf(remote);
        });
    }

    public CompletableFuture<Void> clear() {
        return database.submit(db -> {
            try (var remove = db.prepareStatement("DELETE FROM network_player WHERE origin = ?")) {
                remove.setString(1, origin);
                remove.executeUpdate();
            }
            return null;
        });
    }
}
