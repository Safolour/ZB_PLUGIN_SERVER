package zb.lib.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import zb.lib.storage.LobbyDatabase;

final class StatisticsModuleTest {
    @TempDir
    Path temporary;

    @Test
    void aSettlementCommitsOnceAndRejectsConflictingRetriesAcrossRestart() {
        Path file = temporary.resolve("stats.sqlite3");
        UUID id = UUID.randomUUID();
        var alex = player("Alex", 12, 9, 6, 3);
        var steve = player("Steve", 7, 0, 0, 0);
        var settlement = match(id, "cc", true, 40, 360_000, List.of(alex, steve));
        AtomicInteger notifications = new AtomicInteger();
        try (LobbyDatabase database = new LobbyDatabase(file)) {
            var statistics = new StatisticsModule(database, result -> notifications.incrementAndGet());
            assertEquals(StatisticsModule.WriteResult.INSERTED, statistics.recordSettlement(settlement).join());
            var reordered = match(id, "cc", true, 40, 360_000, List.of(steve, alex));
            assertEquals(StatisticsModule.WriteResult.DUPLICATE, statistics.recordSettlement(reordered).join());
            assertEquals(1, notifications.get());
        }
        try (LobbyDatabase reopened = new LobbyDatabase(file)) {
            var statistics = new StatisticsModule(reopened, result -> notifications.incrementAndGet());
            var conflict = match(id, "cc", true, 41, 360_000, List.of(alex, steve));
            assertEquals(StatisticsModule.WriteResult.CONFLICT, statistics.recordSettlement(conflict).join());
            assertEquals(1L, statistics.profile(null, alex.uuid()).join().get(StatMetric.WINS));
            assertEquals(1, notifications.get());
        }
    }

    @Test
    void aggregatesRealResultsByMapAndOrdersTimesAscending() {
        var alex = player("Alex", 12, 9, 6, 3);
        var steve = player("Steve", 37, 6, 4, 2);
        var sam = player("Sam", 1, 0, 0, 0);
        try (LobbyDatabase database = new LobbyDatabase(temporary.resolve("stats.sqlite3"))) {
            var statistics = new StatisticsModule(database, ignored -> {});
            statistics.recordSettlement(match(UUID.randomUUID(), "cc", true, 40, 360_000, List.of(alex))).join();
            statistics.recordSettlement(match(UUID.randomUUID(), "cc", true, 40, 290_000, List.of(steve))).join();
            statistics.recordSettlement(match(UUID.randomUUID(), "lab", false, 58, 99_000, List.of(alex, sam))).join();
            assertEquals(List.of("Steve", "Alex"), statistics.top("cc", StatMetric.FASTEST_WIN_MS, 10).join().stream()
                    .map(StatisticsModule.RankEntry::playerName).toList());
            assertEquals(24L, statistics.profile(null, alex.uuid()).join().get(StatMetric.ZOMBIE_KILLS));
            assertEquals(58L, statistics.profile(null, alex.uuid()).join().get(StatMetric.HIGHEST_ROUND));
            assertEquals(6666L, statistics.profile(null, alex.uuid()).join().get(StatMetric.HIT_RATE));
            assertEquals(12L, statistics.profile("lab", alex.uuid()).join().get(StatMetric.ZOMBIE_KILLS));
            assertFalse(statistics.profile("lab", sam.uuid()).join().containsKey(StatMetric.HIT_RATE));
            assertEquals(0, statistics.top("lab", StatMetric.FASTEST_WIN_MS, 10).join().size());
            assertThrows(IllegalArgumentException.class, () -> match(UUID.randomUUID(), "cc", true, 40, 360_000, List.of(alex, alex)));
        }
    }

    @Test
    void modeRanksKeepLegacySettlementsInTheMapTotalOnly() {
        var alex = player("Alex", 12, 9, 6, 3);
        UUID id = UUID.randomUUID();
        Instant endedAt = Instant.parse("2026-11-29T10:00:00Z");
        try (LobbyDatabase database = new LobbyDatabase(temporary.resolve("stats.sqlite3"))) {
            var statistics = new StatisticsModule(database, ignored -> {});
            statistics.recordSettlement(match(UUID.randomUUID(), "dd", true, 40, 400_000, List.of(alex))).join();
            var normal = new MatchResult(id, "dd", endedAt, true, 30, 300_000, List.of(alex), "normal");
            var endless = new MatchResult(id, "dd", endedAt, true, 30, 300_000, List.of(alex), "endless");
            assertEquals(StatisticsModule.WriteResult.INSERTED, statistics.recordSettlement(normal).join());
            assertEquals(StatisticsModule.WriteResult.DUPLICATE, statistics.recordSettlement(normal).join());
            assertEquals(StatisticsModule.WriteResult.CONFLICT, statistics.recordSettlement(endless).join());
            assertEquals(70L, statistics.top("dd", StatMetric.TOTAL_ROUNDS, 10).join().getFirst().value());
            assertEquals(30L, statistics.top("dd", "normal", StatMetric.TOTAL_ROUNDS, 10).join().getFirst().value());
            assertEquals(List.of(), statistics.top("dd", "endless", StatMetric.TOTAL_ROUNDS, 10).join());
        }
    }

    private static MatchResult match(UUID id, String gameId, boolean won, int round, long time, List<MatchResult.Player> players) {
        return new MatchResult(id, gameId, Instant.parse("2026-11-29T10:00:00Z"), won, round, time, players);
    }

    private static MatchResult.Player player(String name, long kills, long shots, long hits, long headshots) {
        return new MatchResult.Player(UUID.randomUUID(), name, kills, 0, 0, 0, 0, 0, shots, hits, headshots);
    }
}
