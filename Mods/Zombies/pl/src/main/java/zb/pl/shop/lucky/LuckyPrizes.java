package zb.pl.shop.lucky;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Month;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import zb.pl.weapon.Gun;

/** Standard prize presentations and a map-supplied schedule of unlocks. */
public final class LuckyPrizes {
    public record Prize(String id, String item, String model, String type) {
        public Text name() { return LuckyPrizes.name(id); }

        public Identifier itemModel() {
            var gun = type.equals("gun") ? Gun.named(id) : null;
            return gun != null ? gun.itemModel() : Identifier.of(model);
        }

        ItemStack icon() {
            var stack = Registries.ITEM.get(Identifier.of(item)).getDefaultStack();
            stack.set(DataComponentTypes.ITEM_MODEL, itemModel());
            return stack;
        }
    }

    public record Entry(Prize prize, int round, String season) {}
    private record Unlock(String id, int round, String season) {}

    private static final Map<String, Prize> STANDARD = Arrays.stream(read(LuckyPrizes.class,
                    "/zb_pl/lucky_prizes.json", Prize[].class))
            .collect(Collectors.toUnmodifiableMap(Prize::id, Function.identity()));
    private final List<Entry> entries;

    public LuckyPrizes(List<Entry> entries) { this.entries = List.copyOf(entries); }

    /** Resolves an ordered map unlock table against the standard prize presentations. */
    public static LuckyPrizes load(Class<?> resourceOwner, String resource) {
        var entries = Arrays.stream(read(resourceOwner, resource, Unlock[].class)).map(unlock -> {
            var prize = STANDARD.get(unlock.id());
            if (prize == null) throw new IllegalArgumentException("Unknown lucky prize " + unlock.id() + " in " + resource);
            return new Entry(prize, unlock.round(), unlock.season());
        }).toList();
        return new LuckyPrizes(entries);
    }

    static Text name(String id) { return Text.translatable("zb.luckychest.item." + id); }

    public List<Prize> available(int round, Month month) {
        String season = switch (month) {
            case MARCH, APRIL, MAY -> "spring";
            case JUNE, JULY, AUGUST -> "summer";
            case SEPTEMBER, OCTOBER, NOVEMBER -> "autumn";
            default -> "winter";
        };
        return entries.stream().filter(entry -> round >= entry.round() && (entry.season() == null || entry.season().equals(season)))
                .map(Entry::prize).toList();
    }

    private static <T> T read(Class<?> owner, String resource, Class<T> type) {
        try (var stream = Objects.requireNonNull(owner.getResourceAsStream(resource), resource);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Objects.requireNonNull(new Gson().fromJson(reader, type), resource);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read lucky prizes from " + resource, e);
        }
    }
}
