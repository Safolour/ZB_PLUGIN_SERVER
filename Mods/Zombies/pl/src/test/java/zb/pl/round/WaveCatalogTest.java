package zb.pl.round;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import zb.pl.match.WaveClock;
import zb.pl.map.NuclearBombEncounter;
import zb.pl.map.ObserverEyes;
import zb.pl.mob.boss.LamdaBoss;

class WaveCatalogTest {
    @Test
    void loadsAllRoundsAndPreservesAuthoredFields() {
        var catalog = WaveCatalog.load();
        assertEquals(70, catalog.size());
        int waveCount = 0;
        for (int round = 1; round <= catalog.size(); round++) waveCount += catalog.round(round).wave().size();
        assertEquals(525, waveCount);
        assertEquals(400, catalog.round(70).wave().getFirst().time());
        assertEquals("creation/origin/0", catalog.round(70).wave().getLast().mob().getFirst().id());
    }

    @Test
    void round32RestoresAllEightMeteorsAtMagmaSpawners() {
        var round = WaveCatalog.load().round(32);
        var meteors = new ArrayList<EventWave>();
        for (var wave : round.wave()) {
            for (var mob : wave.mob()) {
                if (!mob.id().equals("nether/ashes/meteor/0")) continue;
                assertEquals("magma", mob.spawner());
                meteors.add(new EventWave(round.round(), wave.wave(), mob.spawnCount()));
            }
        }
        assertEquals(List.of(new EventWave(32, 1, 1), new EventWave(32, 2, 2), new EventWave(32, 3, 1),
                new EventWave(32, 4, 1), new EventWave(32, 5, 2), new EventWave(32, 6, 1)), meteors);
        assertEquals(42, new WaveClock<>(round.wave()).unspawned());
    }

    @Test
    void allThreeMissileEventsKeepTheirAuthoredWaveAndCount() {
        assertEquals(List.of(new EventWave(45, 5, 1), new EventWave(55, 6, 1), new EventWave(65, 4, 1)),
                eventWaves(NuclearBombEncounter.SPAWN));
    }

    @Test
    void lamdaKeepsAllNineWaveEntriesIncludingTheDoubleSpawn() {
        assertEquals(List.of(new EventWave(60, 6, 1), new EventWave(63, 4, 1), new EventWave(63, 6, 1),
                new EventWave(66, 3, 1), new EventWave(66, 5, 1), new EventWave(66, 7, 1),
                new EventWave(69, 2, 1), new EventWave(69, 4, 1), new EventWave(69, 6, 2)), eventWaves(LamdaBoss.SPAWN));
    }

    private static List<EventWave> eventWaves(String event) {
        var catalog = WaveCatalog.load();
        return IntStream.rangeClosed(1, catalog.size()).boxed()
                .flatMap(round -> catalog.round(round).wave().stream().flatMap(wave -> wave.mob().stream()
                        .filter(mob -> mob.id().equals(event))
                        .map(mob -> new EventWave(round, wave.wave(), mob.spawnCount()))))
                .toList();
    }

    private record EventWave(int round, int wave, int count) {}

    @Test
    void observerEyesSpawnOnceFromTheAuthoredZeroCountAndClearInOriginWaveZero() {
        var catalog = WaveCatalog.load();
        var eye = catalog.round(50).wave().get(4).mob().stream()
                .filter(mob -> mob.id().equals(ObserverEyes.SPAWN)).findFirst().orElseThrow();
        assertEquals(0, eye.count());
        assertEquals(1, eye.spawnCount());

        var origin = new WaveClock<>(catalog.round(70).wave());
        assertEquals(-1, origin.currentWave());
        for (int tick = 0; tick <= 200; tick++) origin.tick(wave -> {});
        assertEquals(0, origin.currentWave());
        assertEquals(200, origin.remainingTicks());
        for (int tick = 0; tick < 200; tick++) origin.tick(wave -> {});
        assertEquals(1, origin.currentWave());
    }

    @Test
    void firstRoundFiresFourGroupsAtTheSourceTickIntervals() {
        var clock = new WaveClock<>(WaveCatalog.load().round(1).wave());
        var delivered = new ArrayList<Integer>();
        assertEquals(16, clock.unspawned());
        for (int tick = 0; tick <= 500; tick++) {
            int now = tick;
            clock.tick(wave -> delivered.add(now));
        }
        assertEquals(List.of(0, 200, 300, 400, 500), delivered);
        assertEquals(0, clock.unspawned());
        assertTrue(clock.complete());
    }
}
