package zb.lib.instance;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstanceRuntimeTest {
    @TempDir Path directory;
    private final RoomName name = RoomName.parse("PL #1");

    @Test
    void standaloneNameIsIndependentOfThePanelMotd() throws Exception {
        Files.writeString(directory.resolve("server.properties"), "motd=PL\n");
        Files.writeString(directory.resolve(StandaloneRoom.MARKER), "room-name=PL #1\ncheats=true\nmanual-start=true\n");
        assertEquals(name, InstanceRuntime.readRoomName(directory));
        try (var runtime = InstanceRuntime.open(directory, name)) {
            assertTrue(runtime.cheats());
            assertTrue(runtime.manualStart());
            assertTrue(runtime.standalone());
        }
    }

    @Test
    void legacyStandaloneAndManagedRoomsStillReadTheirNamesFromMotd() throws Exception {
        var properties = directory.resolve("server.properties");
        Files.writeString(properties, "motd=PL #7\n");
        assertEquals(new RoomName("PL", 7), InstanceRuntime.readRoomName(directory));
        Files.createFile(directory.resolve(StandaloneRoom.MARKER));
        assertEquals(new RoomName("PL", 7), InstanceRuntime.readRoomName(directory));
        Files.writeString(properties, "motd=PL\n");
        assertThrows(IllegalArgumentException.class, () -> InstanceRuntime.readRoomName(directory));
    }

    @Test
    void standaloneKeepsItsIdentityAndLocksTheDirectory() throws Exception {
        Files.createFile(directory.resolve(StandaloneRoom.MARKER));
        InstanceId identity;
        try (var runtime = InstanceRuntime.open(directory, name)) {
            identity = runtime.identity();
            assertEquals(name, identity.name());
            assertThrows(IOException.class, () -> InstanceRuntime.open(directory, name));
        }
        try (var runtime = InstanceRuntime.open(directory, name)) {
            assertEquals(identity, runtime.identity());
        }
        Path other = Files.createDirectory(directory.resolve("another-server"));
        Files.createFile(other.resolve(StandaloneRoom.MARKER));
        try (var runtime = InstanceRuntime.open(other, name)) {
            assertNotEquals(identity.roomId(), runtime.identity().roomId());
        }
    }

    @Test
    void standaloneStorageFailureReleasesTheServerLock() throws Exception {
        Files.createFile(directory.resolve(StandaloneRoom.MARKER));
        Path data = Files.createFile(directory.resolve("data"));
        assertThrows(IOException.class, () -> InstanceRuntime.open(directory, name));
        Files.delete(data);
        try (var runtime = InstanceRuntime.open(directory, name)) {
            assertEquals("PL #1", runtime.identity().serverName());
        }
    }

    @Test
    void ordinaryRoomsStillRequireTheManagedLaunchParameters() {
        assertThrows(IllegalStateException.class, () -> InstanceRuntime.open(directory, name));
    }
}
