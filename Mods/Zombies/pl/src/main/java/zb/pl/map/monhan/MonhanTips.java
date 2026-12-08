package zb.pl.map.monhan;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

/** The tooltips and tip list carry original keys without embedding gameplay logic. */
final class MonhanTips {
    static final Feed DATA = load();
    record Feed(List<Tip> tips, List<Enemy> enemies) {}
    record Tip(String key, List<String> arguments) {
        Text text() { return MonhanDialogue.caption(key, arguments.stream().map(MonhanDialogue::caption).toArray()); }
    }
    record Enemy(int index, String name, List<Row> rows) {}
    record Row(String wrapper, String key, String hover) {
        Text text() {
            var value = Text.translatable(key);
            if (hover != null) value.styled(style -> style.withHoverEvent(new HoverEvent.ShowText(Text.translatable(hover))));
            return wrapper.endsWith(".tab") ? Text.translatable(wrapper).append(value) : Text.translatable(wrapper, value);
        }
    }

    private MonhanTips() {}

    private static Feed load() {
        try (var stream = Objects.requireNonNull(MonhanTips.class.getResourceAsStream("/zb_pl/monhan_tips.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Feed.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read PL Monhan tips", e);
        }
    }
}
