package zb.pl.debug;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KitStoreTest {
    @TempDir Path directory;

    @Test
    void kitsPersistAcrossStoreInstancesAndRemainPlayerScoped() throws Exception {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        var store = new KitStore(directory.resolve("kits.sqlite3"));
        store.save(first, "opening", "{\"inventory\":[]}");
        assertEquals("{\"inventory\":[]}", store.load(first, "opening"));
        assertNull(store.load(second, "opening"));
        assertTrue(new KitStore(directory.resolve("kits.sqlite3")).rename(first, "opening", "renamed"));
        assertEquals(java.util.List.of("renamed"), store.list(first));
        assertTrue(store.delete(first, "renamed"));
        assertTrue(store.list(first).isEmpty());
    }

    @Test
    void kitNamesCannotEscapeTheNameContract() {
        assertDoesNotThrow(() -> KitStore.requireName("run_1-A"));
        for (String invalid : new String[]{"", "../escape", "kit with spaces", "a".repeat(33)}) {
            assertThrows(IllegalArgumentException.class, () -> KitStore.requireName(invalid));
        }
    }
}
