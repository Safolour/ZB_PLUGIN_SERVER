package zb.pl.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.util.Identifier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class ScreenTransitionResourceTest {
    @ParameterizedTest
    @CsvSource({"IRIS, 1", "NOISE, 5"})
    void titleUsesTheMatchingControlPixel(MatchNotices.Transition effect, int marker) throws Exception {
        var root = Path.of(System.getProperty("pl.resourceAssets"));
        var title = MatchNotices.screenTransition(effect, 0x8900ce);
        assertEquals(Identifier.ofVanilla("screen/transition"), title.getStyle().getFont());
        assertEquals(0x8900ce, title.getStyle().getColor().getRgb());
        try (var font = Files.newBufferedReader(root.resolve("font/screen/transition.json"))) {
            var providers = JsonParser.parseReader(font).getAsJsonObject().getAsJsonArray("providers");
            assertEquals(1, providers.size());
            var bitmap = providers.get(0).getAsJsonObject();
            assertEquals("bitmap", bitmap.get("type").getAsString());
            assertEquals(1, bitmap.get("height").getAsInt());
            assertEquals(-1024, bitmap.get("ascent").getAsInt());
            var rows = bitmap.getAsJsonArray("chars");
            var imagePath = root.resolve("textures").resolve(Identifier.of(bitmap.get("file").getAsString()).getPath());
            var image = ImageIO.read(imagePath.toFile());
            assertEquals(16, image.getWidth());
            assertEquals(2, image.getHeight());
            assertEquals(title.getString().charAt(0), rows.get(0).getAsString().charAt(marker - 1));
            assertEquals(0xfd000000 | marker, image.getRGB(marker - 1, 0));
        }
    }
}
