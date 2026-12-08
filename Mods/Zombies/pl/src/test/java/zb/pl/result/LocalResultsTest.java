package zb.pl.result;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalResultsTest {
    @TempDir Path root;

    @Test
    void persistsOnceAndProtectsAnExistingMatchFromConflicts() throws Exception {
        Path path = root.resolve("matches.sqlite");
        var store = new LocalResults(path);
        UUID id = UUID.randomUUID();
        Instant when = Instant.now();
        var player = new CompletedMatch.Player(UUID.randomUUID(), "Example", 1, 0, 1, 1, 0, 3, 10, 8, 4);
        var match = new CompletedMatch(id, when, false, 1, 6500, List.of(player));
        assertEquals(LocalResults.Write.INSERTED, store.save(match));
        var reopened = new LocalResults(path);
        assertEquals(match, reopened.find(id).orElseThrow());
        assertEquals(LocalResults.Write.DUPLICATE, reopened.save(match));
        assertEquals(LocalResults.Write.CONFLICT, reopened.save(new CompletedMatch(id, when, true, 1, 6500, List.of(player))));
        assertEquals(match, reopened.find(id).orElseThrow());
    }
}
