package zb.lib.tab;

import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.world.GameMode;
import zb.lib.mixin.PlayerListEntries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

/** Shows server-qualified local and remote entries on the native player list. */
public final class TabListModule {
    private final String serverName;
    private final Map<UUID, Map<UUID, PresenceStore.Online>> byViewer = new HashMap<>();
    private Map<UUID, PresenceStore.Online> remote = Map.of();
    private final MinecraftServer server;
    private boolean localDisplayEnabled = true;

    public TabListModule(MinecraftServer server, String serverName) {
        this.server = server;
        this.serverName = serverName;
    }

    public String serverName() { return serverName; }

    public static Text format(String serverName, String playerName) {
        return Text.translatableWithFallback("zb.lobby.tab.player", "%1$s | %2$s", serverName, playerName);
    }

    /** Called when the vanilla player list is sent on the server thread. */
    @Nullable
    public Text localDisplayName(String playerName) {
        return localDisplayEnabled ? format(serverName(), playerName) : null;
    }

    public void synchronize(Map<UUID, PresenceStore.Online> entries) {
        this.remote = entries;
        var manager = server.getPlayerManager();
        var viewers = manager.getPlayerList();
        var localIds = viewers.stream().map(player -> player.getUuid()).collect(java.util.stream.Collectors.toSet());
        byViewer.keySet().retainAll(localIds);
        var next = new HashMap<>(localDisplayEnabled ? remote : Map.<UUID, PresenceStore.Online>of());
        next.keySet().removeAll(localIds);
        var snapshot = Map.copyOf(next);
        for (var viewer : viewers) {
            var previous = byViewer.getOrDefault(viewer.getUuid(), Map.of());
            var removed = previous.keySet().stream().filter(id -> !next.containsKey(id) && !localIds.contains(id)).toList();
            if (!removed.isEmpty()) viewer.networkHandler.sendPacket(new PlayerRemoveS2CPacket(removed));
            var added = next.values().stream().filter(entry -> !entry.equals(previous.get(entry.id()))).toList();
            if (!added.isEmpty()) {
                var packet = new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.ADD_PLAYER,
                        PlayerListS2CPacket.Action.UPDATE_LISTED, PlayerListS2CPacket.Action.UPDATE_DISPLAY_NAME), List.of());
                ((PlayerListEntries) packet).zombies$setEntries(added.stream().map(entry -> new PlayerListS2CPacket.Entry(
                        entry.id(), new GameProfile(entry.id(), entry.name()), true, 0, GameMode.ADVENTURE,
                        format(entry.serverName(), entry.name()), true, 0, null)).toList());
                viewer.networkHandler.sendPacket(packet);
            }
            byViewer.put(viewer.getUuid(), snapshot);
        }
    }

    /** A network bridge can release or restore local labels, including for players already online. */
    public CompletableFuture<Void> setLocalDisplayEnabled(boolean enabled) {
        return server.submit(() -> {
            if (localDisplayEnabled != enabled) {
                localDisplayEnabled = enabled;
                var players = server.getPlayerManager();
                players.sendToAll(new PlayerListS2CPacket(EnumSet.of(PlayerListS2CPacket.Action.UPDATE_DISPLAY_NAME),
                        players.getPlayerList()));
                synchronize(remote);
            }
        });
    }
}
