package zb.lib.instance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.Properties;
import java.util.UUID;

/** The local room management entry point used by room.cmd. */
public final class InstanceCommand {
    public static final String LIB_FILE = "mods/zombies-lib.jar";
    private static final String ATTRIBUTE_FIX_FILE = "mods/attributefix-fabric-1.21.8-21.8.2.jar";
    private static final String PRICKLE_FILE = "mods/prickle-fabric-1.21.8-21.8.2.jar";
    private static final String ATTRIBUTE_FIX_HEALTH_CONFIG = "config/attributefix/minecraft/max_health.json";
    private static final String ATTRIBUTE_FIX_DAMAGE_CONFIG = "config/attributefix/minecraft/attack_damage.json";
    private static final String[] LEGACY_MODS = {"mods/Zombies.jar", "mods/zb-pl.jar", "mods/Snow-Zombies-Lib.jar"};

    private final Path root;
    private final Path template;
    private final Path runtimeCache;
    private final InstanceRegistry registry;

    public InstanceCommand(Path root) throws IOException, SQLException {
        this(root, root.resolve("template"), null);
    }

    public InstanceCommand(Path root, Path template) throws IOException, SQLException {
        this(root, template, null);
    }

    /** Uses the already-installed server caches to seed each fresh room before Fabric launches. */
    public InstanceCommand(Path root, Path template, Path runtimeCache) throws IOException, SQLException {
        this.root = Files.createDirectories(root).toRealPath();
        this.template = template.toRealPath();
        this.runtimeCache = runtimeCache == null ? null : runtimeCache.toRealPath();
        String mapCode = RoomName.requireMapCode(RoomName.readMotd(this.template));
        this.registry = new InstanceRegistry(this.root.resolve(InstanceRuntime.DATABASE), mapCode);
    }

    public static void main(String[] args) {
        if (!validUsage(args)) {
            System.err.println("Usage: room.cmd create <port> | run <number> | release <number> | list");
            System.exit(2);
        }
        try {
            int exitCode = new InstanceCommand(Path.of(".")).execute(args);
            if (exitCode != 0) System.exit(exitCode);
        } catch (IllegalArgumentException | IOException | SQLException failure) {
            System.err.println(failure.getMessage());
            System.exit(1);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            System.exit(130);
        }
    }

    private static boolean validUsage(String[] args) {
        return switch (args.length) {
            case 1 -> args[0].equals("list");
            case 2 -> args[0].equals("create") || args[0].equals("run") || args[0].equals("release");
            default -> false;
        };
    }

    private int execute(String[] args) throws IOException, SQLException, InterruptedException {
        if (args[0].equals("list")) {
            registry.rooms().forEach(InstanceCommand::printRoom);
            return 0;
        }
        int argument = Integer.parseInt(args[1]);
        return switch (args[0]) {
            case "create" -> {
                printRoom(create(argument));
                yield 0;
            }
            case "run" -> run(find(argument));
            case "release" -> {
                var room = find(argument);
                release(room.identity());
                System.out.println("Released " + room.identity().serverName());
                yield 0;
            }
            default -> throw new IllegalArgumentException("Unknown room action");
        };
    }

    public InstanceRegistry.Room create(int port) throws IOException, SQLException {
        return create(port, false);
    }

    public InstanceRegistry.Room create(int port, boolean cheats) throws IOException, SQLException {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port: " + port);
        for (String name : new String[]{"world/level.dat", "world/region/r.0.0.mca", "server.properties",
                "fabric-server-launch.jar", "resources.zip", "eula.txt"}) {
            if (!Files.isRegularFile(template.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Missing template file: " + name);
            }
        }
        requireGameMod(template);
        UUID roomId = UUID.randomUUID();
        Path directory = InstanceRuntime.roomDirectory(root, roomId);
        Files.createDirectories(directory.getParent());
        Files.createDirectory(directory);
        try {
            copyTemplate(template, directory);
            seedRuntimeCaches(directory);
            try (var launch = InstanceLock.take(directory.resolve(InstanceLock.LAUNCH))) {
                var room = registry.allocate(roomId, port, cheats);
                try {
                    updateProperties(directory, room, false);
                } catch (IOException failure) {
                    try {
                        registry.release(room.identity());
                    } catch (SQLException rollback) {
                        failure.addSuppressed(rollback);
                    }
                    throw failure;
                }
                return room;
            }
        } catch (IOException | SQLException | RuntimeException failure) {
            // A private, never-started copy can be discarded only after checking it has no reservation.
            try {
                if (registry.rooms().stream().noneMatch(room -> room.identity().roomId().equals(roomId))) {
                    removeFailedCopy(directory);
                }
            } catch (IOException | SQLException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    private void removeFailedCopy(Path directory) throws IOException {
        if (!directory.toRealPath().equals(directory) || !directory.getParent().getParent().equals(root)) {
            throw new IOException("Copy directory is outside the expected local root: " + directory);
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    private static void copyTemplate(Path template, Path directory) throws IOException {
        try (var paths = Files.walk(template)) {
            for (var iterator = paths.iterator(); iterator.hasNext();) {
                Path source = iterator.next();
                if (source.equals(template)) continue;
                Path target = directory.resolve(template.relativize(source));
                if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(target);
                else if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) Files.copy(source, target);
                else throw new IOException("Unsupported template file: " + source);
            }
        }
    }

    private void seedRuntimeCaches(Path directory) throws IOException {
        if (runtimeCache == null) return;
        for (String name : new String[]{"libraries", "versions"}) {
            Path source = runtimeCache.resolve(name);
            if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) continue;
            Path target = directory.resolve(name);
            copyDirectory(source, target);
        }
    }

    private static void copyDirectory(Path source, Path target) throws IOException {
        try (var paths = Files.walk(source)) {
            for (Path entry : paths.toList()) {
                if (entry.equals(source)) continue;
                Path destination = target.resolve(source.relativize(entry));
                if (Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) Files.createDirectories(destination);
                else if (Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) {
                    if (!Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) Files.copy(entry, destination);
                } else throw new IOException("Unsupported runtime cache entry: " + entry);
            }
        }
    }

    public InstanceRegistry.Room find(int number) throws IOException, SQLException {
        return registry.find(number).orElseThrow(() -> new IOException("No active room #" + number));
    }

    private int run(InstanceRegistry.Room room) throws IOException, SQLException, InterruptedException {
        try (var running = launch(room, null)) {
            return running.process().waitFor();
        }
    }

    public RunningRoom launch(InstanceRegistry.Room room, RoomConnection connection) throws IOException, SQLException {
        var identity = room.identity();
        Path directory = InstanceRuntime.roomDirectory(root, identity.roomId());
        var launchLock = InstanceLock.take(directory.resolve(InstanceLock.LAUNCH));
        try {
            verifyReservation(identity);
            try (var idle = InstanceLock.take(directory.resolve(InstanceLock.SERVER))) {
                updateRoomMods(directory);
                requireGameMod(directory);
                updateProperties(directory, room, connection != null);
                Files.deleteIfExists(RoomStatus.file(directory));
            }
            String javaExecutable = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            var arguments = new java.util.ArrayList<>(java.util.List.of(javaExecutable, "-Xms512M", "-Xmx2G",
                    "-D" + InstanceRuntime.ROOT_PROPERTY + "=" + root,
                    "-D" + InstanceRuntime.ID_PROPERTY + "=" + identity.roomId()));
            if (connection != null) {
                if (!root.equals(connection.dataRoot().toRealPath())) throw new IOException("Rooms must use the lobby data directory");
                arguments.add("-D" + InstanceRuntime.LOBBY_HOST_PROPERTY + "=" + connection.lobbyHost());
                arguments.add("-D" + InstanceRuntime.LOBBY_PORT_PROPERTY + "=" + connection.lobbyPort());
            }
            arguments.addAll(java.util.List.of("-jar", "fabric-server-launch.jar", "nogui"));
            var processBuilder = new ProcessBuilder(arguments).directory(directory.toFile());
            if (connection == null) processBuilder.inheritIO();
            else processBuilder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(directory.resolve("console.log").toFile()));
            return new RunningRoom(processBuilder.start(), launchLock);
        } catch (IOException | SQLException | RuntimeException failure) {
            try { launchLock.close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    public static final class RunningRoom implements AutoCloseable {
        private final Process process;
        private final InstanceLock lock;

        private RunningRoom(Process process, InstanceLock lock) {
            this.process = process;
            this.lock = lock;
        }

        public Process process() { return process; }

        @Override
        public void close() throws IOException { lock.close(); }
    }

    public Path directory(InstanceId id) { return InstanceRuntime.roomDirectory(root, id.roomId()); }
    public java.util.List<InstanceRegistry.Room> rooms() throws SQLException { return registry.rooms(); }

    public String mapCode() { return registry.mapCode(); }

    private String serverMod() {
        return "mods/zombies-" + RoomName.requireMapCode(registry.mapCode()).toLowerCase(java.util.Locale.ROOT) + ".jar";
    }

    private String[] requiredRuntimeFiles() { return new String[]{LIB_FILE, ATTRIBUTE_FIX_FILE, PRICKLE_FILE,
            ATTRIBUTE_FIX_HEALTH_CONFIG, ATTRIBUTE_FIX_DAMAGE_CONFIG, serverMod()}; }

    void updateRoomMods(Path directory) throws IOException {
        requireGameMod(template);
        for (String relative : requiredRuntimeFiles()) {
            Path current = directory.resolve(relative);
            if (Files.exists(current) && Files.mismatch(template.resolve(relative), current) == -1) continue;
            Files.createDirectories(current.getParent());
            Path temporary = Files.createTempFile(current.getParent(), "game-", ".tmp");
            try {
                Files.copy(template.resolve(relative), temporary, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, current, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
        for (String legacy : LEGACY_MODS) Files.deleteIfExists(directory.resolve(legacy));
    }

    private void requireGameMod(Path directory) throws IOException {
        for (String file : requiredRuntimeFiles()) {
            if (!Files.isRegularFile(directory.resolve(file), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Deploy " + file + " in " + directory);
            }
        }
        for (String legacy : LEGACY_MODS) {
            if (Files.exists(directory.resolve(legacy))) {
                throw new IOException("Remove legacy gameplay jars from " + directory.resolve("mods"));
            }
        }
    }

    private static void updateProperties(Path directory, InstanceRegistry.Room room, boolean linked) throws IOException {
        Path file = directory.resolve("server.properties");
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        properties.setProperty("server-port", Integer.toString(room.port()));
        properties.setProperty("motd", room.identity().serverName());
        if (linked) properties.setProperty("accepts-transfers", "true");
        if (room.cheats()) properties.setProperty("max-players", Integer.toString(Integer.MAX_VALUE));
        Path temporary = Files.createTempFile(directory, "server-", ".properties");
        try {
            try (var writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, null);
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public void release(InstanceId identity) throws IOException, SQLException {
        Path directory = InstanceRuntime.roomDirectory(root, identity.roomId());
        try (var launch = InstanceLock.take(directory.resolve(InstanceLock.LAUNCH));
             var stopped = InstanceLock.take(directory.resolve(InstanceLock.SERVER))) {
            verifyReservation(identity);
            if (!registry.release(identity)) throw new IOException("Room reservation changed");
        }
    }

    private void verifyReservation(InstanceId identity) throws IOException, SQLException {
        if (!find(identity.number()).identity().equals(identity)) {
            throw new IOException("Room reservation changed");
        }
    }

    private static void printRoom(InstanceRegistry.Room room) {
        System.out.printf("%s  port=%d  room=%s%n", room.identity().serverName(), room.port(), room.identity().roomId());
    }
}
