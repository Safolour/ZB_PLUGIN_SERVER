package zb.pl.round;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import zb.pl.match.WaveClock;

/** Authored wave data. Runtime support for each spawn and trigger is checked independently. */
public final class WaveCatalog {
    public record Mob(String id, int count, String spawner, String spanwer) {
        public int spawnCount() { return spawner == null ? 0 : Math.max(1, count); }

        public Mob {
            Objects.requireNonNull(id);
            if (count < 0 || (spawner == null) == (spanwer == null)) throw new IllegalArgumentException("Bad spawn: " + id);
        }
    }

    public record Wave(int wave, int time, int extra, int complete, int nostartsound, List<Mob> mob) implements WaveClock.Step {
        public Wave {
            if (wave < 0 || time < 0) throw new IllegalArgumentException("Bad wave " + wave);
            mob = List.copyOf(mob);
        }

        @Override public int unspawned() { return mob.stream().mapToInt(Mob::count).sum(); }
    }

    public record Round(int round, List<Wave> wave) {
        public Round {
            wave = List.copyOf(wave);
            if (wave.isEmpty()) throw new IllegalArgumentException("Missing first wave for round " + round);
            for (int i = 0; i < wave.size(); i++) {
                if (wave.get(i).wave() != i) throw new IllegalArgumentException("Out of order in round " + round);
            }
        }
    }

    private final List<Round> rounds;

    private WaveCatalog(List<Round> rounds) {
        this.rounds = List.copyOf(rounds);
        for (int i = 0; i < this.rounds.size(); i++) {
            if (this.rounds.get(i).round() != i + 1) throw new IllegalArgumentException("Out of order PL rounds");
        }
    }

    public static WaveCatalog load() {
        try (var stream = Objects.requireNonNull(WaveCatalog.class.getResourceAsStream("/zb_pl/waves.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new WaveCatalog(new Gson().fromJson(reader, new TypeToken<List<Round>>() {}.getType()));
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load PL wave data", error);
        }
    }

    public Round round(int number) { return rounds.get(number - 1); }

    public int size() { return rounds.size(); }
}
