package zb.pl.settings;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import zb.pl.settings.PlPreferences.Detail;
import zb.pl.settings.PlPreferences.Preference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalPlSettingsTest {
    @TempDir Path directory;

    @Test
    void persistingIndependentOptionsDoesNotOverwriteOtherPlayers() throws Exception {
        var database = directory.resolve("settings.sqlite");
        var store = new LocalPlSettings(database);
        var player = UUID.randomUUID();
        var other = UUID.randomUUID();
        assertEquals(PlPreferences.DEFAULT, store.load(player));
        store.set(player, Preference.VISION, 1);
        store.set(player, Preference.WEAPON, 2);
        store.set(player, Preference.OTHER, 1);
        store.set(other, Preference.OTHER, 2);
        var reopened = new LocalPlSettings(database);
        assertEquals(new PlPreferences(true, Detail.OFF, Detail.FEWER), reopened.load(player));
        assertEquals(new PlPreferences(false, Detail.ALL, Detail.OFF), reopened.load(other));
    }
}
