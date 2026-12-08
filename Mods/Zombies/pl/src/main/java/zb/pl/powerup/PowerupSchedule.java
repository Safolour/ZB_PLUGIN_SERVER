package zb.pl.powerup;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.math.random.Random;
import zb.pl.powerup.Powerup;

/** Original alternatives are rolled once per match. Per-round rolls run on wave one. */
public final class PowerupSchedule {
    private static final Source SOURCE = load();
    private final Random random;
    private final Map<Powerup, List<List<Integer>>> selected = new EnumMap<>(Powerup.class);
    private boolean bonusGoldAssigned;

    public PowerupSchedule(Random random) { this.random = random; }

    public void reset() {
        selected.clear();
        for (Powerup effect : Powerup.values()) {
            var choices = SOURCE.tables.get(effect.id);
            if (choices != null) selected.put(effect, choices.get(random.nextInt(choices.size())));
        }
        bonusGoldAssigned = false;
    }

    public List<Powerup> forWave(int round, int wave) {
        var drops = new ArrayList<Powerup>();
        if (wave == 1) {
            int bonus = random.nextInt(11) + round;
            if (!bonusGoldAssigned && round >= 5 && round <= 15 && bonus >= 15) {
                drops.add(Powerup.BONUSGOLD);
                bonusGoldAssigned = true;
            }
            if (random.nextInt(3) == 0) drops.add(round <= 40 ? Powerup.DOUBLEGOLD : Powerup.TRIPLEGOLD);
            if (random.nextInt(10) == 0) drops.add(Powerup.CARPENTER);
        }
        var key = List.of(round, wave);
        selected.forEach((effect, waves) -> {
            if (waves.contains(key)) drops.add(effect);
        });
        return drops;
    }

    private static Source load() {
        try (var stream = Objects.requireNonNull(PowerupSchedule.class.getResourceAsStream("/zb_pl/powerups.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Source.class);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read PL power-up schedule", failure);
        }
    }

    private record Source(Map<String, List<List<List<Integer>>>> tables) {}
}
