package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class GunTrailsTest {
    @Test
    void authoredPatternsHaveUniqueIdsAndUsableSamplingIntervals() throws Exception {
        var source = GunTrailsTest.class.getResourceAsStream("/zb_pl/gun_trails.json");
        assertNotNull(source);
        try (var reader = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            var ids = new HashSet<String>();
            for (var row : JsonParser.parseReader(reader).getAsJsonArray()) {
                var pattern = row.getAsJsonObject();
                String id = pattern.get("id").getAsString();
                assertTrue(ids.add(id), id);
                assertTrue(pattern.get("stride").getAsInt() > 0, id);
                var cues = pattern.getAsJsonArray("cues");
                assertFalse(cues.isEmpty(), id);
                for (var element : cues) {
                    var cue = element.getAsJsonObject();
                    assertFalse(cue.get("effect").getAsString().isBlank(), id);
                    assertTrue(cue.get("first").getAsInt() <= cue.get("last").getAsInt(), id);
                }
            }
            assertTrue(ids.contains("practicegun"));
        }
    }
}
