package zb.lib.games;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;

final class GameDirectoryTest {
    @Test
    void createRoomForwardsSelectedGameWithoutChangingTheLiveSnapshot() {
        var directory = new GameDirectory();
        UUID player = UUID.randomUUID();
        assertEquals(GameDirectory.JoinResult.UNAVAILABLE, directory.createRoom(player, "lab").toCompletableFuture().join());
        assertThrows(IllegalArgumentException.class, () -> directory.createRoom(player, "invalid map"));

        var result = new CompletableFuture<GameDirectory.JoinResult>();
        directory.setGateway(new GameDirectory.JoinGateway() {
            @Override
            public CompletionStage<GameDirectory.JoinResult> join(UUID playerId, String serverId) {
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.NOT_FOUND);
            }

            @Override
            public CompletionStage<GameDirectory.JoinResult> rejoin(UUID playerId) {
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.NOT_FOUND);
            }

            @Override
            public CompletionStage<GameDirectory.JoinResult> createRoom(UUID playerId, String gameId) {
                assertEquals(player, playerId);
                assertEquals("lab", gameId);
                return result;
            }
        });
        var request = directory.createRoom(player, "lab");
        result.complete(GameDirectory.JoinResult.ACCEPTED);
        assertEquals(GameDirectory.JoinResult.ACCEPTED, request.toCompletableFuture().join());
        assertEquals(List.of(), directory.list("lab"));
    }

    @Test
    void creationProgressIsForwardedWithoutChangingTheLiveSnapshot() {
        var directory = new GameDirectory();
        UUID player = UUID.randomUUID();
        var progress = new java.util.ArrayList<GameDirectory.CreationProgress>();
        directory.setGateway(new GameDirectory.JoinGateway() {
            @Override
            public CompletionStage<GameDirectory.JoinResult> join(UUID playerId, String serverId) {
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.NOT_FOUND);
            }

            @Override
            public CompletionStage<GameDirectory.JoinResult> rejoin(UUID playerId) {
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.NOT_FOUND);
            }

            @Override
            public CompletionStage<GameDirectory.JoinResult> createRoom(UUID playerId, String gameId, boolean cheats,
                                                                       java.util.function.Consumer<GameDirectory.CreationProgress> listener) {
                assertEquals(player, playerId);
                assertEquals("lab", gameId);
                assertTrue(cheats);
                listener.accept(new GameDirectory.CreationProgress(GameDirectory.CreationStage.COPYING_MAP, null));
                listener.accept(new GameDirectory.CreationProgress(GameDirectory.CreationStage.STARTING_SERVER, "PL #2"));
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.ACCEPTED);
            }
        });

        var result = directory.createRoom(player, "lab", true, progress::add).toCompletableFuture().join();
        assertEquals(GameDirectory.JoinResult.ACCEPTED, result);
        assertEquals(List.of(
                new GameDirectory.CreationProgress(GameDirectory.CreationStage.COPYING_MAP, null),
                new GameDirectory.CreationProgress(GameDirectory.CreationStage.STARTING_SERVER, "PL #2")), progress);
        assertEquals(List.of(), directory.list("lab"));
    }

    @Test
    void snapshotsFilterByGameAndValidateTransfersAgainstCurrentState() {
        var ready = new GameDirectory.RunningServer("game-a", "cc", 1, 4, GameDirectory.Phase.WAITING, true);
        var full = new GameDirectory.RunningServer("game-b", "dd", 4, 4, GameDirectory.Phase.PLAYING, true);
        var directory = new GameDirectory();
        UUID player = UUID.randomUUID();
        assertEquals(List.of(), directory.list("cc"));
        directory.replaceSnapshot(List.of(ready, full));
        assertEquals(List.of(ready), directory.list("cc"));
        assertEquals(GameDirectory.JoinResult.UNAVAILABLE, directory.join(player, "cc", "game-a").toCompletableFuture().join());
        assertEquals(GameDirectory.JoinResult.FULL, directory.join(player, "dd", "game-b").toCompletableFuture().join());
        assertEquals(GameDirectory.JoinResult.NOT_FOUND, directory.join(player, "dd", "game-a").toCompletableFuture().join());
        assertThrows(IllegalArgumentException.class, () -> directory.replaceSnapshot(List.of(ready, ready)));
        directory.setGateway(new GameDirectory.JoinGateway() {
            @Override
            public CompletionStage<GameDirectory.JoinResult> join(UUID playerId, String serverId) {
                assertEquals(player, playerId);
                assertEquals("game-a", serverId);
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.ACCEPTED);
            }

            @Override
            public CompletionStage<GameDirectory.JoinResult> rejoin(UUID playerId) {
                return CompletableFuture.completedFuture(GameDirectory.JoinResult.NOT_FOUND);
            }
        });
        assertEquals(GameDirectory.JoinResult.ACCEPTED, directory.join(player, "cc", "game-a").toCompletableFuture().join());
        directory.replaceSnapshot(List.of());
        assertEquals(GameDirectory.JoinResult.NOT_FOUND, directory.join(player, "cc", "game-a").toCompletableFuture().join());
    }
}
