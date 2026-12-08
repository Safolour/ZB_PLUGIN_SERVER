package zb.lib.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import zb.lib.storage.LobbyDatabase;

final class SettingsStoreTest {
    @TempDir
    Path temporary;

    @Test
    void defaultsAndIndependentUpdatesPersistByUuid() {
        Path file = temporary.resolve("settings.sqlite3");
        UUID player = UUID.randomUUID();
        try (LobbyDatabase database = new LobbyDatabase(file)) {
            var settings = new SettingsStore(database);
            assertEquals(PlayerSettings.DEFAULT, settings.load(player).join());
            var updateMusic = settings.set(player, PlayerSettings.Key.MUSIC, "surround");
            var updateVision = settings.set(player, PlayerSettings.Key.NIGHT_VISION, "on");
            assertFalse(updateMusic.join().nightVision());
            assertEquals(PlayerSettings.Music.SURROUND, updateVision.join().music());
            settings.set(player, PlayerSettings.Key.WEAPON_PARTICLES, "off").join();
        }
        try (LobbyDatabase reopened = new LobbyDatabase(file)) {
            var settings = new SettingsStore(reopened);
            PlayerSettings persisted = settings.load(player).join();
            assertEquals(PlayerSettings.Music.SURROUND, persisted.music());
            assertTrue(persisted.nightVision());
            assertEquals(PlayerSettings.Particles.OFF, persisted.weaponParticles());
            assertEquals(PlayerSettings.Particles.ALL, persisted.otherParticles());
            assertEquals(PlayerSettings.DEFAULT, settings.load(UUID.randomUUID()).join());
        }
    }
}
