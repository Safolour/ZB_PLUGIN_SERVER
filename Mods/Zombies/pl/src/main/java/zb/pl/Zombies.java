package zb.pl;

import java.io.IOException;
import java.sql.SQLException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zb.lib.instance.InstanceId;
import zb.lib.instance.InstanceRuntime;
import zb.lib.instance.RoomName;
import zb.pl.map.MapRuntime;
import zb.pl.map.MapRuntimes;

/** Single Fabric entry point for all registered arena maps. */
public final class Zombies implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("zombies");
    private static MapRuntime selectedMap;
    private static InstanceRuntime instance;

    public static MapRuntime map() { return selectedMap; }
    public static InstanceRuntime instance() { return instance; }
    public static InstanceId identity() { return instance == null ? null : instance.identity(); }

    public static int roomPermissionLevel(int vanillaLevel) {
        return instance != null && instance.cheats() ? Math.max(vanillaLevel, 2) : vanillaLevel;
    }

    @Override
    public void onInitialize() {
        var directory = FabricLoader.getInstance().getGameDir();
        RoomName roomName;
        try {
            roomName = InstanceRuntime.readRoomName(directory);
            selectedMap = MapRuntimes.create(roomName.mapCode());
        } catch (IOException | IllegalArgumentException failure) {
            throw new IllegalStateException("Cannot select the room map: " + failure.getMessage(), failure);
        }
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            try {
                instance = InstanceRuntime.open(directory, roomName);
            } catch (IOException | SQLException failure) {
                throw new IllegalStateException("Cannot claim " + roomName.displayName(), failure);
            }
        });
        selectedMap.register();
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (instance == null) return;
            try {
                instance.close();
            } catch (IOException failure) {
                LOGGER.error("Cannot close the room lock", failure);
            } finally {
                instance = null;
            }
        });
    }
}
