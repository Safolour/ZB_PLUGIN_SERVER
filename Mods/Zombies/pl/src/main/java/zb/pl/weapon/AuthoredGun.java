package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Trade, magazine and display values extracted from the authored weapon definitions. */
public record AuthoredGun(String id, String family, String previous, String upgrade, String model, int rank, int descriptionLines,
                   boolean enchantment, boolean burstLore, int ammo, int magazine, int rate, int reload, int halfBlockSteps,
                   int damage, int gold, int criticalGold, int extraRounds, int extraDelay, int punch, int pierce, int reflection,
                   int waveTicks, int wavePunch, int bounces, int split, int splitLife, int splitBounces, int splitDamage, int speed) {
    private static final Map<String, AuthoredGun> TABLE = load();

    static AuthoredGun get(String id) { return Objects.requireNonNull(TABLE.get(id), id); }

    private static Map<String, AuthoredGun> load() {
        try (var stream = Objects.requireNonNull(AuthoredGun.class.getResourceAsStream("/zb_pl/guns.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Arrays.stream(new Gson().fromJson(reader, AuthoredGun[].class))
                    .collect(Collectors.toUnmodifiableMap(AuthoredGun::id, Function.identity()));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load the weapon catalog", e);
        }
    }
}
