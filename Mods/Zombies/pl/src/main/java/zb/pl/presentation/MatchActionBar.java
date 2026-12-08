package zb.pl.presentation;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** The player sees one action bar per frame, with the authored priority between systems. */
public final class MatchActionBar {
    public enum Priority { RECOVERY, WEAPON_STATUS, WEAPON_CHARGE, WINDOW, SHOP }

    private final Map<UUID, EnumMap<Priority, Text>> frame = new HashMap<>();
    private final Set<UUID> shown = new HashSet<>();

    public void show(ServerPlayerEntity player, Priority priority, Text text) {
        frame.computeIfAbsent(player.getUuid(), ignored -> new EnumMap<>(Priority.class)).put(priority, text);
    }

    public void withdraw(ServerPlayerEntity player, Priority priority) {
        var messages = frame.get(player.getUuid());
        if (messages != null) messages.remove(priority);
    }

    public void flush(List<ServerPlayerEntity> online) {
        for (var player : online) {
            if (player.isRemoved()) continue;
            var id = player.getUuid();
            var messages = frame.get(id);
            if (messages != null && !messages.isEmpty()) {
                var text = messages.values().iterator().next();
                player.sendMessage(text, true);
            } else if (shown.contains(id)) player.sendMessage(Text.empty(), true);
        }
        shown.clear();
        frame.forEach((id, messages) -> { if (!messages.isEmpty()) shown.add(id); });
        frame.clear();
    }

    public void reset() {
        frame.clear();
        shown.clear();
    }
}
