package zb.lib.games;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.function.Supplier;
import zb.lib.stats.MatchResult;

/** In-memory directory of live child servers; the bridge publishes authoritative full snapshots. */
public final class GameDirectory {
    private volatile Map<String, RunningServer> active = Map.of();
    private volatile JoinGateway gateway;

    /** The child-server coordinator publishes its entire live room roster in one update. */
    public void replaceSnapshot(Collection<RunningServer> servers) {
        Map<String, RunningServer> next = new HashMap<>();
        for (RunningServer server : servers) {
            if (next.putIfAbsent(server.serverId(), server) != null) {
                throw new IllegalArgumentException("Duplicate server ID: " + server.serverId());
            }
        }
        active = Map.copyOf(next);
    }

    public Map<String, RunningServer> snapshot() { return active; }

    /** Total room occupancy for the entrance holograms; does not include lobby players. */
    public int activePlayerCount() {
        return active.values().stream().mapToInt(RunningServer::onlinePlayers).sum();
    }

    public List<RunningServer> list(String gameId) {
        return active.values().stream().filter(server -> server.gameId().equals(gameId))
                .sorted(Comparator.comparing(RunningServer::serverId)).toList();
    }

    public void setGateway(JoinGateway gateway) {
        this.gateway = gateway;
    }

    public CompletionStage<JoinResult> join(UUID player, String gameId, String serverId) {
        RunningServer current = active.get(serverId);
        if (current == null || !current.gameId().equals(gameId)) {
            return CompletableFuture.completedFuture(JoinResult.NOT_FOUND);
        }
        if (!current.joinable() || current.phase() == Phase.ENDING) {
            return CompletableFuture.completedFuture(JoinResult.CLOSED);
        }
        if (current.onlinePlayers() >= current.capacity()) {
            return CompletableFuture.completedFuture(JoinResult.FULL);
        }
        JoinGateway route = gateway;
        return route == null ? CompletableFuture.completedFuture(JoinResult.UNAVAILABLE)
                : forward(() -> route.join(player, serverId));
    }

    public boolean canCreate(String gameId) {
        JoinGateway route = gateway;
        return route != null && route.canCreate(gameId);
    }

    public CompletionStage<JoinResult> createRoom(UUID player, String gameId) {
        return createRoom(player, gameId, false);
    }

    public CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats) {
        return createRoom(player, gameId, cheats, ignored -> {});
    }

    public CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats,
                                                   Consumer<CreationProgress> progress) {
        MatchResult.requireGameId(gameId);
        Objects.requireNonNull(progress);
        JoinGateway route = gateway;
        return route == null ? CompletableFuture.completedFuture(JoinResult.UNAVAILABLE)
                : forward(() -> route.createRoom(player, gameId, cheats, progress));
    }

    public CompletionStage<JoinResult> rejoin(UUID player) {
        JoinGateway route = gateway;
        return route == null ? CompletableFuture.completedFuture(JoinResult.UNAVAILABLE)
                : forward(() -> route.rejoin(player));
    }

    private static CompletionStage<JoinResult> forward(Supplier<CompletionStage<JoinResult>> send) {
        try {
            return Objects.requireNonNull(send.get());
        } catch (RuntimeException failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }

    public void clear() {
        active = Map.of();
        gateway = null;
    }

    public record RunningServer(String serverId, String gameId, int onlinePlayers, int capacity,
                                Phase phase, boolean joinable, String displayName, boolean cheats) {
        public RunningServer(String serverId, String gameId, int onlinePlayers, int capacity, Phase phase, boolean joinable) {
            this(serverId, gameId, onlinePlayers, capacity, phase, joinable, serverId, false);
        }

        public RunningServer {
            if (serverId == null || !serverId.matches("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,63}")) {
                throw new IllegalArgumentException("Invalid server ID: " + serverId);
            }
            MatchResult.requireGameId(gameId);
            Objects.requireNonNull(phase);
            Objects.requireNonNull(displayName);
            if (capacity <= 0 || onlinePlayers < 0 || onlinePlayers > capacity) {
                throw new IllegalArgumentException("Invalid server player count");
            }
        }
    }

    public enum CreationStage { COPYING_MAP, STARTING_SERVER }

    public record CreationProgress(CreationStage stage, String serverName) {
        public CreationProgress {
            Objects.requireNonNull(stage);
            if ((stage == CreationStage.STARTING_SERVER) != (serverName != null)) {
                throw new IllegalArgumentException("A room name is required only after map copy");
            }
        }
    }

    public enum Phase { WAITING, PLAYING, ENDING }

    public enum JoinResult { ACCEPTED, UNAVAILABLE, NOT_FOUND, FULL, CLOSED }

    public interface JoinGateway {
        CompletionStage<JoinResult> join(UUID player, String serverId);
        CompletionStage<JoinResult> rejoin(UUID player);

        default boolean canCreate(String gameId) { return false; }

        default CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats) {
            return cheats ? CompletableFuture.completedFuture(JoinResult.UNAVAILABLE) : createRoom(player, gameId);
        }

        default CompletionStage<JoinResult> createRoom(UUID player, String gameId, boolean cheats,
                                                       Consumer<CreationProgress> progress) {
            Objects.requireNonNull(progress);
            return createRoom(player, gameId, cheats);
        }

        /** Running rooms enter the directory only after their game is ready. */
        default CompletionStage<JoinResult> createRoom(UUID player, String gameId) {
            return CompletableFuture.completedFuture(JoinResult.UNAVAILABLE);
        }
    }
}
