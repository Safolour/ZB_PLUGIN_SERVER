package zb.lib.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import zb.lib.games.GameDirectory;

/** A ready room publishes a short-lived status. An old process cannot advertise a re-used slot. */
public record RoomStatus(UUID roomId, GameDirectory.Phase phase, int online, int capacity, Instant at) {
    private static final Duration TTL = Duration.ofSeconds(15);

    public RoomStatus {
        java.util.Objects.requireNonNull(roomId);
        java.util.Objects.requireNonNull(phase);
        java.util.Objects.requireNonNull(at);
        if (online < 0 || capacity < 1 || online > capacity) throw new IllegalArgumentException("Invalid room occupancy");
    }

    static Path file(Path directory) { return directory.resolve("zombies-room.status"); }

    public void publish(Path directory) throws IOException {
        Path temporary = Files.createTempFile(directory, "room-status-", ".tmp");
        try {
            Files.writeString(temporary, "%s %s %d %d %d%n".formatted(roomId, phase, online, capacity, at.toEpochMilli()));
            Files.move(temporary, file(directory), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static void remove(Path directory) throws IOException { Files.deleteIfExists(file(directory)); }

    public static Optional<RoomStatus> read(Path directory, UUID expectedRoom, Instant now) throws IOException {
        Path file = file(directory);
        if (!Files.isRegularFile(file)) return Optional.empty();
        String[] parts = Files.readString(file).strip().split(" ");
        if (parts.length != 5) return Optional.empty();
        try {
            var status = new RoomStatus(UUID.fromString(parts[0]), GameDirectory.Phase.valueOf(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Instant.ofEpochMilli(Long.parseLong(parts[4])));
            if (!status.roomId.equals(expectedRoom) || status.at.isAfter(now.plusSeconds(5))
                    || !status.at.plus(TTL).isAfter(now)) return Optional.empty();
            return Optional.of(status);
        } catch (IllegalArgumentException parse) {
            return Optional.empty();
        }
    }
}
