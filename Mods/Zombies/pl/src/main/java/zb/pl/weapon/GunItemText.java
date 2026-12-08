package zb.pl.weapon;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;

/** Static item names and tooltips, with original text components resolved at extraction. */
record GunItemText(Text name, List<Text> lore) {
    private static final Map<String, GunItemText> ITEMS = load();

    static GunItemText forGun(String id) { return Objects.requireNonNull(ITEMS.get(id), id); }

    private static Map<String, GunItemText> load() {
        var resource = Objects.requireNonNull(GunItemText.class.getResourceAsStream("/zb_pl/gun_text.json"));
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return Arrays.stream(new Gson().fromJson(reader, Source[].class))
                    .collect(Collectors.toUnmodifiableMap(Source::id, Source::decode));
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid gun item text", failure);
        }
    }

    private static Text text(JsonElement value) {
        return TextCodecs.CODEC.parse(JsonOps.INSTANCE, value).getOrThrow();
    }

    private record Source(String id, JsonElement name, List<JsonElement> lore) {
        GunItemText decode() {
            try {
                return new GunItemText(text(name), lore.stream().map(GunItemText::text).toList());
            } catch (IllegalStateException failure) {
                throw new IllegalStateException("Invalid item text for " + id, failure);
            }
        }
    }
}
