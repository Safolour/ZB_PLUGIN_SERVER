package zb.pl.settings;

import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import zb.lib.settings.PlayerSettings;
import zb.lib.settings.SettingsStore;
import zb.pl.settings.PlPreferences.Detail;
import zb.pl.settings.PlPreferences.Preference;

/** Adapts the preparation room's original controls to the shared settings. */
public record SharedPlSettings(SettingsStore store) implements PlSettings.Store {
    @Override public PlPreferences load(UUID player) throws SQLException { return await(store.load(player)); }

    @Override public PlPreferences set(UUID player, Preference preference, int value) throws SQLException {
        var key = switch (preference) {
            case VISION -> PlayerSettings.Key.NIGHT_VISION;
            case WEAPON -> PlayerSettings.Key.WEAPON_PARTICLES;
            case OTHER -> PlayerSettings.Key.OTHER_PARTICLES;
        };
        String option = preference == Preference.VISION ? (value == 1 ? "on" : "off")
                : Detail.decode(value).name().toLowerCase(Locale.ROOT);
        return await(store.set(player, key, option));
    }

    private static PlPreferences await(CompletableFuture<PlayerSettings> result) throws SQLException {
        try {
            var settings = result.join();
            return new PlPreferences(settings.nightVision(), Detail.valueOf(settings.weaponParticles().name()),
                    Detail.valueOf(settings.otherParticles().name()));
        } catch (CompletionException failure) {
            throw new SQLException("Cannot access shared player settings", failure.getCause());
        }
    }
}
