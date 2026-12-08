package zb.lib.settings;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import zb.lib.storage.LobbyDatabase;

public final class SettingsStore {
    private final LobbyDatabase database;

    public SettingsStore(LobbyDatabase database) {
        this.database = Objects.requireNonNull(database);
    }

    public CompletableFuture<PlayerSettings> load(UUID player) {
        return database.submit(db -> read(db, player));
    }

    public CompletableFuture<PlayerSettings> set(UUID player, PlayerSettings.Key key, String value) {
        key.update(PlayerSettings.DEFAULT, value);
        return database.submit(db -> {
            PlayerSettings updated = key.update(read(db, player), value);
            try (PreparedStatement write = db.prepareStatement("""
                    INSERT INTO player_settings(player_uuid, setting, value) VALUES (?, ?, ?)
                    ON CONFLICT(player_uuid, setting) DO UPDATE SET value = excluded.value
                    """)) {
                write.setString(1, player.toString());
                write.setString(2, key.id());
                write.setString(3, value);
                write.executeUpdate();
            }
            return updated;
        });
    }

    private static PlayerSettings read(Connection db, UUID player) throws SQLException {
        PlayerSettings settings = PlayerSettings.DEFAULT;
        try (PreparedStatement query = db.prepareStatement("SELECT setting, value FROM player_settings WHERE player_uuid = ?")) {
            query.setString(1, player.toString());
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    String id = rows.getString(1);
                    for (PlayerSettings.Key key : PlayerSettings.Key.values()) {
                        if (key.id().equals(id)) {
                            settings = key.update(settings, rows.getString(2));
                            break;
                        }
                    }
                }
            }
        }
        return settings;
    }
}
