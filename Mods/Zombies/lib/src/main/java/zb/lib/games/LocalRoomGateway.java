package zb.lib.games;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lib.games.GameDirectory.JoinResult;
import zb.lib.instance.InstanceCommand;
import zb.lib.instance.InstanceRegistry;
import zb.lib.instance.RoomConnection;
import zb.lib.instance.RoomStatus;
import zb.lib.storage.ZombiesData;

/** Managed single-host room launch and native transfer. Off-thread for all process and disk work. */
public final class LocalRoomGateway implements GameDirectory.JoinGateway, AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("zombies-rooms");
    private static final Duration START_TIMEOUT = Duration.ofMinutes(5);
    private final MinecraftServer server;
    private final GameDirectory directory;
    private final Config config;
    private final RoomConnection connection;
    private final Map<String, InstanceCommand> commands;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("zombies-room-supervisor").factory());
    private final Map<String, Managed> managed = new LinkedHashMap<>();
    private final Map<UUID, String> previousRooms = new HashMap<>();
    private final Map<UUID, CompletableFuture<JoinResult>> pending = new HashMap<>();
    private volatile Map<String, Target> visible = Map.of();
    private volatile boolean closed;

    public static LocalRoomGateway install(MinecraftServer server, GameDirectory directory) {
        var root = server.getRunDirectory();
        var file = root.resolve("zombies-rooms.properties");
        if (!Files.isRegularFile(file)) return null;
        try {
            var config = Config.read(file);
            var gateway = new LocalRoomGateway(server, directory, config);
            directory.setGateway(gateway);
            gateway.worker.scheduleWithFixedDelay(gateway::syncSafely, 0, 500, TimeUnit.MILLISECONDS);
            return gateway;
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot load " + file, failure);
        } catch (SQLException failure) {
            throw new IllegalStateException("Cannot open the room registry", failure);
        }
    }

    private LocalRoomGateway(MinecraftServer server, GameDirectory directory, Config config) throws IOException, SQLException {
        this.server = server;
        this.directory = directory;
        this.config = config;
        connection = new RoomConnection(ZombiesData.root(server.getRunDirectory()), config.host, server.getServerPort());
        var entries = new LinkedHashMap<String, InstanceCommand>();
        for (var entry : config.templates.entrySet()) {
            entries.put(entry.getKey(), new InstanceCommand(connection.dataRoot(), entry.getValue(), server.getRunDirectory()));
        }
        if (entries.values().stream().map(InstanceCommand::mapCode).distinct().count() != entries.size()) {
            throw new IllegalArgumentException("Multiple games point at the same map template");
        }
        commands = Map.copyOf(entries);
    }

    @Override public boolean canCreate(String gameId) { return !closed && commands.containsKey(gameId); }

    @Override public CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats) {
        return createRoom(player, gameId, cheats, ignored -> {});
    }

    @Override public CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats,
                                                             Consumer<GameDirectory.CreationProgress> progress) {
        if (!canCreate(gameId)) return completed(JoinResult.UNAVAILABLE);
        var viewer = server.getPlayerManager().getPlayer(player);
        if (viewer == null) return completed(JoinResult.NOT_FOUND);
        var result = new CompletableFuture<JoinResult>();
        try {
            worker.execute(() -> create(viewer, gameId, cheats, result, progress));
        } catch (RejectedExecutionException stopped) {
            result.complete(JoinResult.CLOSED);
        }
        return result;
    }

    private void create(ServerPlayerEntity viewer, String gameId, boolean cheats,
                        CompletableFuture<JoinResult> request, Consumer<GameDirectory.CreationProgress> progress) {
        if (closed) { request.complete(JoinResult.CLOSED); return; }
        UUID player = viewer.getUuid();
        if (pending.putIfAbsent(player, request) != null) { request.complete(JoinResult.CLOSED); return; }
        var command = commands.get(gameId);
        InstanceRegistry.Room room = null;
        try {
            int port = findPort();
            if (port == -1) { complete(player, request, JoinResult.FULL); return; }
            publishProgress(progress, new GameDirectory.CreationProgress(GameDirectory.CreationStage.COPYING_MAP, null));
            room = command.create(port, cheats);
            publishProgress(progress, new GameDirectory.CreationProgress(GameDirectory.CreationStage.STARTING_SERVER,
                    room.identity().serverName()));
            var child = command.launch(room, connection);
            var entry = new Managed(command, room, child, viewer, request, Instant.now().plus(START_TIMEOUT));
            managed.put(id(room), entry);
            child.process().onExit().thenRun(() -> {
                try {
                    worker.execute(this::syncSafely);
                } catch (RejectedExecutionException stopped) {
                    cleanup(entry);
                }
            });
        } catch (IOException | SQLException | RuntimeException error) {
            LOG.error("Cannot start a {} room", gameId, error);
            if (room != null) release(command, room);
            complete(player, request, JoinResult.UNAVAILABLE);
        }
    }

    private int findPort() throws SQLException {
        var ports = new java.util.HashSet<Integer>();
        for (var command : commands.values()) for (var room : command.rooms()) ports.add(room.port());
        ports.add(server.getServerPort());
        for (int port = config.firstPort; port <= config.lastPort; port++) {
            if (ports.contains(port)) continue;
            try (var socket = new ServerSocket()) {
                socket.setReuseAddress(false);
                socket.bind(new InetSocketAddress(port));
                return port;
            } catch (IOException inUse) { /* Handle a host process occupying this port. */ }
        }
        return -1;
    }

    private void syncSafely() {
        try { sync(); } catch (IOException | SQLException | RuntimeException failure) {
            if (!closed) LOG.warn("Cannot refresh the Zombies room directory", failure);
        }
    }

    private void sync() throws SQLException, IOException {
        if (closed) return;
        for (var iterator = managed.values().iterator(); iterator.hasNext();) {
            var room = iterator.next();
            if (!room.child.process().isAlive()) {
                iterator.remove();
                cleanup(room);
                complete(room.viewer.getUuid(), room.request, JoinResult.UNAVAILABLE);
            } else if (pending.get(room.viewer.getUuid()) == room.request && !Instant.now().isBefore(room.deadline)) {
                LOG.warn("{} did not become ready; see {}", room.room.identity().serverName(), room.command.directory(room.room.identity()));
                complete(room.viewer.getUuid(), room.request, JoinResult.UNAVAILABLE);
                requestStop(room);
            }
        }
        var snapshot = new ArrayList<GameDirectory.RunningServer>();
        var targets = new HashMap<String, Target>();
        Instant now = Instant.now();
        for (var entry : commands.entrySet()) {
            for (var room : entry.getValue().rooms()) {
                var status = RoomStatus.read(entry.getValue().directory(room.identity()), room.identity().roomId(), now);
                if (status.isEmpty()) continue;
                var state = status.get();
                String id = id(room);
                var view = new GameDirectory.RunningServer(id, entry.getKey(), state.online(), state.capacity(), state.phase(),
                        state.phase() != GameDirectory.Phase.ENDING, room.identity().serverName(), room.cheats());
                targets.put(id, new Target(view, room.port()));
                snapshot.add(view);
            }
        }
        visible = Map.copyOf(targets);
        directory.replaceSnapshot(snapshot);
        for (var entry : managed.values()) {
            var target = targets.get(id(entry.room));
            if (target == null || !target.view.joinable() || pending.get(entry.viewer.getUuid()) != entry.request) continue;
            if (entry.routing) continue;
            entry.routing = true;
            server.execute(() -> {
                var status = transfer(entry.viewer, target);
                try { worker.execute(() -> complete(entry.viewer.getUuid(), entry.request, status)); }
                catch (RejectedExecutionException stopped) { entry.request.complete(JoinResult.CLOSED); }
            });
        }
    }

    @Override public CompletionStage<JoinResult> join(UUID player, String serverId) {
        var viewer = server.getPlayerManager().getPlayer(player);
        return completed(transfer(viewer, visible.get(serverId)));
    }

    @Override public CompletionStage<JoinResult> rejoin(UUID player) { return join(player, previousRooms.getOrDefault(player, "")); }

    private JoinResult transfer(ServerPlayerEntity viewer, Target target) {
        if (closed) return JoinResult.CLOSED;
        if (target == null || !target.equals(visible.get(target.view.serverId()))) return JoinResult.NOT_FOUND;
        if (viewer == null || server.getPlayerManager().getPlayer(viewer.getUuid()) != viewer) return JoinResult.NOT_FOUND;
        if (!target.view.joinable()) return JoinResult.CLOSED;
        if (target.view.onlinePlayers() >= target.view.capacity()) return JoinResult.FULL;
        previousRooms.put(viewer.getUuid(), target.view.serverId());
        viewer.closeHandledScreen();
        viewer.networkHandler.sendPacket(new ServerTransferS2CPacket(config.host, target.port));
        return JoinResult.ACCEPTED;
    }

    private void complete(UUID player, CompletableFuture<JoinResult> request, JoinResult result) {
        pending.remove(player, request);
        request.complete(result);
    }

    private static void publishProgress(Consumer<GameDirectory.CreationProgress> progress,
                                        GameDirectory.CreationProgress update) {
        try { progress.accept(update); }
        catch (RuntimeException failure) { LOG.warn("Room creation progress listener failed", failure); }
    }

    private static CompletableFuture<JoinResult> completed(JoinResult value) { return CompletableFuture.completedFuture(value); }
    private static String id(InstanceRegistry.Room room) { return room.identity().roomId().toString(); }

    private static void requestStop(Managed room) {
        if (room.stopping) return;
        room.stopping = true;
        var process = room.child.process();
        try {
            var input = process.getOutputStream();
            input.write("stop\n".getBytes(StandardCharsets.UTF_8));
            input.flush();
        } catch (IOException failure) {
            process.destroy();
        }
        CompletableFuture.delayedExecutor(30, TimeUnit.SECONDS).execute(() -> {
            if (process.isAlive()) process.destroy();
        });
    }

    private static void cleanup(Managed room) {
        if (!room.cleaned.compareAndSet(false, true)) return;
        try { room.child.close(); } catch (IOException failure) { LOG.warn("Cannot release launch lock", failure); }
        release(room.command, room.room);
    }

    private static void release(InstanceCommand command, InstanceRegistry.Room room) {
        try { command.release(room.identity()); }
        catch (IOException | SQLException failure) { LOG.warn("Cannot release {}", room.identity().serverName(), failure); }
    }

    @Override public void close() {
        closed = true;
        var stop = worker.submit(() -> {
            pending.values().forEach(result -> result.complete(JoinResult.CLOSED));
            pending.clear();
            managed.values().forEach(LocalRoomGateway::requestStop);
            managed.values().forEach(room -> {
                try {
                    if (!room.child.process().waitFor(10, TimeUnit.SECONDS)) room.child.process().destroy();
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    room.child.process().destroy();
                }
                if (!room.child.process().isAlive()) cleanup(room);
            });
        });
        worker.shutdown();
        try {
            stop.get(20, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException failure) {
            LOG.warn("Room supervisor shutdown did not finish in time", failure);
        }
    }

    private record Target(GameDirectory.RunningServer view, int port) {}

    private static final class Managed {
        final InstanceCommand command;
        final InstanceRegistry.Room room;
        final InstanceCommand.RunningRoom child;
        final ServerPlayerEntity viewer;
        final CompletableFuture<JoinResult> request;
        final Instant deadline;
        final java.util.concurrent.atomic.AtomicBoolean cleaned = new java.util.concurrent.atomic.AtomicBoolean();
        boolean routing;
        boolean stopping;

        Managed(InstanceCommand command, InstanceRegistry.Room room, InstanceCommand.RunningRoom child,
                ServerPlayerEntity viewer, CompletableFuture<JoinResult> request, Instant deadline) {
            this.command = command;
            this.room = room;
            this.child = child;
            this.viewer = viewer;
            this.request = request;
            this.deadline = deadline;
        }
    }

    record Config(String host, int firstPort, int lastPort, Map<String, Path> templates) {
        static Config read(Path file) throws IOException {
            var properties = new Properties();
            try (var reader = Files.newBufferedReader(file)) { properties.load(reader); }
            String host = RoomConnection.requireHost(properties.getProperty("transfer-host"));
            int first = Integer.parseInt(properties.getProperty("ports.first", "25570"));
            int last = Integer.parseInt(properties.getProperty("ports.last", "25579"));
            if (first < 1 || first > last || last > 65535) throw new IllegalArgumentException("Invalid room port range");
            var templates = new LinkedHashMap<String, Path>();
            for (String key : properties.stringPropertyNames()) {
                if (key.startsWith("template.")) {
                    var game = zb.lib.stats.MatchResult.requireGameId(key.substring("template.".length()));
                    templates.put(game, file.toAbsolutePath().getParent().resolve(properties.getProperty(key)).normalize());
                }
            }
            if (templates.isEmpty()) throw new IllegalArgumentException("No room templates configured");
            return new Config(host, first, last, Map.copyOf(templates));
        }
    }
}
