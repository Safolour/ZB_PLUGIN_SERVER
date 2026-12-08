package zb.lobby.settings;

import zb.lib.settings.PlayerSettings;
import zb.lib.settings.SettingsStore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Loads committed preferences into the lobby session and presents the settings menu. */
public final class SettingsModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("zb_lobby/settings");
    private final Map<UUID, PlayerSettings> loaded = new HashMap<>();
    private final SettingsStore store;
    private final MinecraftServer server;

    public SettingsModule(MinecraftServer server, SettingsStore store) {
        this.server = server;
        this.store = store;
    }

    public PlayerSettings preferences(UUID player) {
        return loaded.getOrDefault(player, PlayerSettings.DEFAULT);
    }

    public void join(ServerPlayerEntity player) {
        loadForSession(player, false);
    }

    private void loadForSession(ServerPlayerEntity player, boolean showMenu) {
        UUID id = player.getUuid();
        var connection = player.networkHandler;
        store.load(id).whenComplete((settings, error) -> server.execute(() -> {
            ServerPlayerEntity current = server.getPlayerManager().getPlayer(id);
            if (current == null || current.networkHandler != connection) {
                return;
            }
            if (error != null) {
                reportError(current, error);
                return;
            }
            loaded.put(id, settings);
            if (showMenu) {
                display(current, settings);
            }
        }));
    }

    public void disconnect(UUID player) {
        loaded.remove(player);
    }

    public int open(ServerPlayerEntity player) {
        PlayerSettings settings = loaded.get(player.getUuid());
        if (settings == null) {
            player.sendMessage(Text.translatable("zb.lobby.settings.loading").formatted(Formatting.YELLOW));
            loadForSession(player, true);
        } else {
            display(player, settings);
        }
        return 1;
    }

    private static void display(ServerPlayerEntity player, PlayerSettings settings) {
        menu(settings).forEach(player::sendMessage);
    }

    static List<Text> menu(PlayerSettings settings) {
        return List.of(
                Text.translatableWithFallback("zb.dialog.monhan.n1", "\n".repeat(17)),
                line(1), line(2),
                line(3, option(PlayerSettings.Key.MUSIC, "normal", 9, settings, Formatting.GREEN),
                        option(PlayerSettings.Key.MUSIC, "surround", 10, settings, Formatting.YELLOW),
                        option(PlayerSettings.Key.MUSIC, "muted", 11, settings, Formatting.RED)),
                line(4, option(PlayerSettings.Key.NIGHT_VISION, "on", 19, settings, Formatting.GREEN),
                        option(PlayerSettings.Key.NIGHT_VISION, "off", 20, settings, Formatting.RED)),
                particles(5, PlayerSettings.Key.WEAPON_PARTICLES, settings),
                particles(6, PlayerSettings.Key.OTHER_PARTICLES, settings),
                line(2), line(7, line(8).styled(style -> style.withClickEvent(new ClickEvent.RunCommand("/lobby")))),
                line(2));
    }

    private static Text particles(int row, PlayerSettings.Key key, PlayerSettings settings) {
        return line(row, option(key, "fewer", 12, settings, Formatting.YELLOW),
                option(key, "all", 13, settings, Formatting.GREEN),
                option(key, "off", 14, settings, Formatting.RED));
    }

    private static MutableText line(int index, Object... args) {
        String key = "zb.settings.tellraw." + index;
        return Text.translatableWithFallback(key, key, args);
    }

    private static Text option(PlayerSettings.Key key, String option, int text, PlayerSettings settings, Formatting active) {
        return line(text).styled(style -> style.withColor(key.value(settings).equals(option) ? active : Formatting.GRAY)
                .withClickEvent(new ClickEvent.RunCommand("/setting " + key.id() + " " + option)));
    }

    public int set(ServerPlayerEntity player, PlayerSettings.Key key, String option) {
        UUID id = player.getUuid();
        var connection = player.networkHandler;
        store.set(id, key, option).whenComplete((settings, error) -> server.execute(() -> {
            ServerPlayerEntity current = server.getPlayerManager().getPlayer(id);
            if (current == null || current.networkHandler != connection) {
                return;
            }
            if (error != null) {
                reportError(current, error);
                return;
            }
            loaded.put(id, settings);
            open(current);
        }));
        return 1;
    }

    private static void reportError(ServerPlayerEntity player, Throwable error) {
        LOGGER.error("Could not access lobby player settings", error);
        player.sendMessage(Text.translatable("zb.lobby.settings.unavailable").formatted(Formatting.RED));
    }
}
