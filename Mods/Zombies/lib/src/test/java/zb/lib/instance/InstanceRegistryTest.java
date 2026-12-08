package zb.lib.instance;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstanceRegistryTest {
    @TempDir Path root;

    @Test
    void keepsLifoOrderAcrossReopenAndRejectsStaleRelease() throws Exception {
        var database = root.resolve("rooms.sqlite");
        var registry = new InstanceRegistry(database, "PL");
        var one = registry.allocate(UUID.randomUUID(), 25567);
        var two = registry.allocate(UUID.randomUUID(), 25568);
        var three = registry.allocate(UUID.randomUUID(), 25569);
        assertEquals("PL #1", one.identity().serverName());
        assertEquals(2, two.identity().number());
        assertEquals(3, three.identity().number());
        assertTrue(registry.release(two.identity()));
        assertTrue(registry.release(one.identity()));

        var reopened = new InstanceRegistry(database, "PL");
        var newOne = reopened.allocate(UUID.randomUUID(), 25570);
        assertEquals(1, newOne.identity().number());
        assertNotEquals(one.identity().roomId(), newOne.identity().roomId());
        assertFalse(reopened.release(one.identity()));
        assertEquals(2, reopened.allocate(UUID.randomUUID(), 25571).identity().number());
        assertEquals(4, reopened.allocate(UUID.randomUUID(), 25572).identity().number());
    }

    @Test
    void rollsBackThePopIfThePortIsAlreadyReserved() throws Exception {
        var registry = new InstanceRegistry(root.resolve("rooms.sqlite"), "PL");
        var one = registry.allocate(UUID.randomUUID(), 25567);
        registry.allocate(UUID.randomUUID(), 25568);
        assertTrue(registry.release(one.identity()));
        assertThrows(SQLException.class, () -> registry.allocate(UUID.randomUUID(), 25568));
        assertEquals(1, registry.allocate(UUID.randomUUID(), 25567).identity().number());
    }

    @Test
    void concurrentAllocationsHaveDistinctNumbers() throws Exception {
        var database = root.resolve("rooms.sqlite");
        var results = new ArrayList<java.util.concurrent.Future<InstanceRegistry.Room>>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (int index = 0; index < 24; index++) {
                int port = 26000 + index;
                results.add(pool.submit(() -> new InstanceRegistry(database, "PL").allocate(UUID.randomUUID(), port)));
            }
            var numbers = new HashSet<Integer>();
            for (var result : results) assertTrue(numbers.add(result.get().identity().number()));
            assertEquals(24, new InstanceRegistry(database, "PL").rooms().size());
        }
    }

    @Test
    void migratesPlReservationsAndKeepsNumbersAndReuseStacksIndependentByMap() throws Exception {
        var database = root.resolve("legacy.sqlite");
        var oldId = UUID.randomUUID();
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var sql = db.createStatement()) {
            sql.executeUpdate("CREATE TABLE pl_room (number INTEGER PRIMARY KEY, room_id TEXT, port INTEGER)");
            sql.executeUpdate("CREATE TABLE pl_free_number (release_order INTEGER PRIMARY KEY AUTOINCREMENT, number INTEGER)");
            try (var insert = db.prepareStatement("INSERT INTO pl_room VALUES (3, ?, 25569)")) {
                insert.setString(1, oldId.toString());
                insert.executeUpdate();
            }
            sql.executeUpdate("INSERT INTO pl_free_number VALUES (2, 2), (3, 1)");
            sql.executeUpdate("PRAGMA user_version = 1");
        }
        var pl = new InstanceRegistry(database, "PL");
        var cc = new InstanceRegistry(database, "CC");
        var ccc = new InstanceRegistry(database, "CCC");
        assertEquals(oldId, pl.find(3).orElseThrow().identity().roomId());
        assertTrue(cc.find(3).isEmpty());
        assertThrows(SQLException.class, () -> cc.allocate(UUID.randomUUID(), 25569));
        var cc1 = cc.allocate(UUID.randomUUID(), 25580);
        assertEquals("CC #1", cc1.identity().serverName());
        assertTrue(cc.release(cc1.identity()));
        assertEquals("CCC #1", ccc.allocate(UUID.randomUUID(), 25581).identity().serverName());
        assertEquals("PL #1", pl.allocate(UUID.randomUUID(), 25582).identity().serverName());
        assertEquals("PL #2", pl.allocate(UUID.randomUUID(), 25583).identity().serverName());
        assertEquals("CC #1", cc.allocate(UUID.randomUUID(), 25580).identity().serverName());
    }

    @Test
    void creationCopiesBeforeTakingANumberAndRollsBackFailedCopies() throws Exception {
        var template = Files.createDirectories(root.resolve("template"));
        Files.writeString(template.resolve("server.properties"), "motd=PL\n");
        var command = new InstanceCommand(root);
        assertThrows(java.io.IOException.class, () -> command.create(25567));
        for (String file : new String[]{"world/level.dat", "world/region/r.0.0.mca",
                InstanceCommand.LIB_FILE, "mods/attributefix-fabric-1.21.8-21.8.2.jar",
                "mods/prickle-fabric-1.21.8-21.8.2.jar",
                "config/attributefix/minecraft/max_health.json",
                "config/attributefix/minecraft/attack_damage.json", "mods/zombies-pl.jar",
                "fabric-server-launch.jar", "resources.zip", "eula.txt"}) {
            Path target = root.resolve("template").resolve(file);
            Files.createDirectories(target.getParent());
            String contents = switch (file) {
                case "config/attributefix/minecraft/max_health.json" -> "{\"modify_range\":{\"value\":true},\"max\":{\"value\":1000000}}";
                case "config/attributefix/minecraft/attack_damage.json" -> "{\"modify_range\":{\"value\":true},\"max\":{\"value\":1000000}}";
                default -> "";
            };
            Files.writeString(target, contents);
        }
        var runtimeCache = Files.createDirectories(root.resolve("runtime-cache"));
        Files.createDirectories(runtimeCache.resolve("libraries/org/example"));
        Files.createDirectories(runtimeCache.resolve("versions/1.21.8"));
        Files.writeString(runtimeCache.resolve("libraries/org/example/loader.jar"), "cached-library");
        Files.writeString(runtimeCache.resolve("versions/1.21.8/server.jar"), "cached-game");
        var cachedCommand = new InstanceCommand(root, template, runtimeCache);
        var room = cachedCommand.create(25567);
        Path directory = InstanceRuntime.roomDirectory(root, room.identity().roomId());
        assertEquals(1, room.identity().number());
        assertTrue(Files.isRegularFile(directory.resolve("mods/zombies-pl.jar")));
        assertTrue(Files.isRegularFile(directory.resolve("mods/attributefix-fabric-1.21.8-21.8.2.jar")));
        assertTrue(Files.isRegularFile(directory.resolve("mods/prickle-fabric-1.21.8-21.8.2.jar")));
        assertEquals("{\"modify_range\":{\"value\":true},\"max\":{\"value\":1000000}}",
                Files.readString(directory.resolve("config/attributefix/minecraft/max_health.json")));
        assertEquals("{\"modify_range\":{\"value\":true},\"max\":{\"value\":1000000}}",
                Files.readString(directory.resolve("config/attributefix/minecraft/attack_damage.json")));
        assertEquals("cached-library", Files.readString(directory.resolve("libraries/org/example/loader.jar")));
        assertEquals("cached-game", Files.readString(directory.resolve("versions/1.21.8/server.jar")));
        var staleMaxHealth = directory.resolve("config/attributefix/minecraft/max_health.json");
        var staleAttributeFix = directory.resolve("mods/attributefix-fabric-1.21.8-21.8.2.jar");
        Files.writeString(staleMaxHealth, "outdated-range");
        Files.writeString(staleAttributeFix, "outdated-mod");
        cachedCommand.updateRoomMods(directory);
        assertEquals(Files.readString(template.resolve("config/attributefix/minecraft/max_health.json")),
                Files.readString(staleMaxHealth));
        assertEquals(Files.readString(template.resolve("mods/attributefix-fabric-1.21.8-21.8.2.jar")),
                Files.readString(staleAttributeFix));
        assertEquals(room.identity().name(), RoomName.read(directory));
        assertThrows(SQLException.class, () -> cachedCommand.create(25567));
        try (var rooms = Files.list(directory.getParent())) {
            assertEquals(1, rooms.count());
        }
        try (var running = InstanceLock.take(directory.resolve(InstanceLock.SERVER))) {
            assertThrows(java.io.IOException.class, () -> command.release(room.identity()));
        }
        cachedCommand.release(room.identity());
        assertTrue(Files.isDirectory(directory));
        assertEquals(1, cachedCommand.create(25567).identity().number());
    }
}
