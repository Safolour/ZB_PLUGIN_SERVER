package zb.lib.chat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lib.storage.LobbyDatabase;
import zb.lib.tab.PresenceStore;
import zb.lib.tab.TabListModule;

/** A node shares chat history, settings and live presence; only the node's server thread touches players. */
public final class SocialNetwork implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("zombies-network");
    private static volatile SocialNetwork current;
    private final MinecraftServer server;
    private final TabListModule tab;
    private final ChatStore chat;
    private final PresenceStore presence;
    private final int serverNumber;
    private final Map<UUID, ChatStore.Line> replies = new HashMap<>();
    private final Map<UUID, PresenceStore.Online> local = new HashMap<>();
    private long chatCursor;
    private boolean readingChat;
    private boolean readingPresence;
    private boolean closed;

    public SocialNetwork(MinecraftServer server, LobbyDatabase db, String name, int number, boolean linked) {
        this.server = server;
        serverNumber = number;
        chat = new ChatStore(db);
        chatCursor = chat.latest().join();
        tab = new TabListModule(server, name);
        presence = linked ? new PresenceStore(db) : null;
        current = this;
    }

    public static SocialNetwork get(MinecraftServer server) {
        var network = current;
        return network != null && network.server == server ? network : null;
    }

    public TabListModule tab() { return tab; }

    public void disconnected(ServerPlayerEntity player) {
        if (closed) return;
        replies.remove(player.getUuid());
        local.remove(player.getUuid());
    }

    public boolean acceptChat(ServerPlayerEntity from, String raw) {
        if (closed) return true;
        var reply = replies.remove(from.getUuid());
        response(from, chat.publish(from.getUuid(), serverNumber, from.getGameProfile().getName(), raw, reply), ignored -> {});
        return false;
    }

    public void tick() {
        int tick = server.getTicks();
        if (tick % 4 == 0 && !readingChat) {
            readingChat = true;
            chat.readAfter(chatCursor).whenComplete((lines, failure) -> server.execute(() -> {
                readingChat = false;
                if (closed) return;
                if (failure != null) { LOG.warn("Cannot refresh network chat", failure); return; }
                for (var line : lines) {
                    server.getPlayerManager().broadcast(ChatPresentation.render(line), false);
                    chatCursor = line.id();
                }
            }));
        }
        if (presence == null || tick % 20 != 0 || readingPresence) return;
        long now = System.currentTimeMillis();
        var snapshot = new HashMap<UUID, PresenceStore.Online>();
        for (var player : server.getPlayerManager().getPlayerList()) {
            snapshot.put(player.getUuid(), local.computeIfAbsent(player.getUuid(), id ->
                    new PresenceStore.Online(id, player.getGameProfile().getName(), tab.serverName(), now)));
        }
        local.keySet().retainAll(snapshot.keySet());
        readingPresence = true;
        presence.refresh(snapshot, now).whenComplete((others, failure) -> server.execute(() -> {
            readingPresence = false;
            if (closed) return;
            if (failure != null) { LOG.warn("Cannot refresh network Tab entries", failure); return; }
            tab.synchronize(others);
        }));
    }

    int selectReply(ServerPlayerEntity player, long id) {
        response(player, chat.find(id), line -> {
            if (line == null) {
                notice(player, "reply_expired", "That message has expired.");
            } else {
                replies.put(player.getUuid(), line);
                player.sendMessage(message("reply_selected", "Your next message will reply to #%s.", id).formatted(Formatting.GREEN));
            }
        });
        return 1;
    }

    int cancelReply(ServerPlayerEntity player) {
        replies.remove(player.getUuid());
        return notice(player, "reply_cancelled", "Reply cancelled.");
    }

    int setting(ServerPlayerEntity player, ChatStore.Setting field, String input) {
        String value = input.strip();
        if (value.equalsIgnoreCase("reset")) value = "";
        if (value.length() > 128) return notice(player, "too_long", "Chat settings must be at most 128 characters.");
        String key = field.name();
        if (!value.isEmpty() && key.endsWith("_COLOR") && !ChatPresentation.validColor(value)) {
            return notice(player, "color", "Enter a Minecraft color name, #RRGGBB, or reset.");
        }
        if (!value.isEmpty() && key.endsWith("_FORMAT") && !ChatPresentation.validFormat(value)) {
            return notice(player, "format", "Formats: bold, italic, underlined, strikethrough, obfuscated, or reset.");
        }
        response(player, chat.set(player.getUuid(), field, value), ignored -> saved(player));
        return 1;
    }

    int clearPrefix(ServerPlayerEntity player) {
        response(player, chat.clearPrefixes(player.getUuid()), ignored -> notice(player, "prefix_cleared", "Prefixes cleared."));
        return 1;
    }

    int prefixInfo(ServerPlayerEntity player) {
        response(player, chat.settings(player.getUuid()), profile -> player.sendMessage(message("prefix_info",
                "Prefixes: %1$s %2$s; format: %3$s; color: %4$s", profile.first(), profile.second(), profile.prefixFormat(), profile.prefixColor())));
        return 1;
    }

    int saved(ServerPlayerEntity player) { return notice(player, "saved", "Chat settings saved."); }

    int help(ServerPlayerEntity player) {
        return notice(player, "help", "/chatprefix first|second|format|color; /chatset format|color|cancel");
    }

    private static int notice(ServerPlayerEntity player, String key, String fallback) {
        player.sendMessage(message(key, fallback));
        return 1;
    }

    private static net.minecraft.text.MutableText message(String key, String fallback, Object... args) {
        return Text.translatableWithFallback("zb.net.chat." + key, fallback, args);
    }

    private <T> void response(ServerPlayerEntity player, CompletableFuture<T> task, Consumer<T> callback) {
        task.whenComplete((result, failure) -> server.execute(() -> {
            if (failure != null) LOG.warn("Network chat database operation failed", failure);
            if (closed || server.getPlayerManager().getPlayer(player.getUuid()) != player) return;
            if (failure == null) callback.accept(result);
            else notice(player, "unavailable", "Chat is temporarily unavailable.");
        }));
    }

    @Override public void close() {
        closed = true;
        if (current == this) current = null;
        if (presence != null) presence.clear().exceptionally(error -> { LOG.warn("Cannot clear Tab presence", error); return null; });
    }
}
