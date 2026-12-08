package zb.pl.settings;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlSettingsTest {
    @Test
    void particleTriggerMatchesLegacyInvalidValueReset() {
        assertEquals(0, PlSettings.normalizeParticle(-1));
        assertEquals(0, PlSettings.normalizeParticle(0));
        assertEquals(1, PlSettings.normalizeParticle(1));
        assertEquals(2, PlSettings.normalizeParticle(2));
        assertEquals(0, PlSettings.normalizeParticle(3));
        assertEquals(0, PlSettings.normalizeParticle(Integer.MAX_VALUE));
    }

    @Test
    void nightVisionTriggerMatchesLegacyBooleanNormalization() {
        assertEquals(0, PlSettings.normalizeVision(-1));
        assertEquals(0, PlSettings.normalizeVision(0));
        assertEquals(1, PlSettings.normalizeVision(1));
        assertEquals(0, PlSettings.normalizeVision(2));
        assertEquals(0, PlSettings.normalizeVision(Integer.MAX_VALUE));
    }

    @Test
    void changeFeedbackTracksOnlyLegacyVisibleOptions() {
        var all = PlPreferences.DEFAULT;
        var vision = new PlPreferences(true, PlPreferences.Detail.ALL, PlPreferences.Detail.ALL);
        var fewerOther = new PlPreferences(false, PlPreferences.Detail.ALL, PlPreferences.Detail.FEWER);
        var weaponOff = new PlPreferences(false, PlPreferences.Detail.OFF, PlPreferences.Detail.ALL);
        assertEquals(java.util.List.of(), PlSettings.feedbackFor(all, all));
        assertEquals(java.util.List.of(new PlSettings.Feedback("zb.nightvision.tellraw.2", null)),
                PlSettings.feedbackFor(all, vision));
        assertEquals(java.util.List.of(new PlSettings.Feedback("zb.particle.tellraw.1", "zb.particle.setting.1")),
                PlSettings.feedbackFor(all, fewerOther));
        assertEquals(java.util.List.of(), PlSettings.feedbackFor(all, weaponOff));
    }

    @Test
    void settingFeedbackTranslationsExistInBothSupportedPackLanguages() throws Exception {
        Path assets = Path.of(System.getProperty("pl.resourceAssets"));
        var keys = new String[]{"zb.nightvision.tellraw.1", "zb.nightvision.tellraw.2",
                "zb.particle.tellraw.1", "zb.particle.setting.0", "zb.particle.setting.1", "zb.particle.setting.2"};
        for (String locale : new String[]{"zh_cn", "en_us"}) {
            try (var reader = Files.newBufferedReader(assets.resolve("lang/" + locale + ".json"))) {
                var translations = JsonParser.parseReader(reader).getAsJsonObject();
                for (String key : keys) assertTrue(translations.has(key), locale + " missing " + key);
            }
        }
    }
}
