package zb.lobby.rules;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameRules;

/** Gameplay rules for the dedicated lobby server. */
public final class LobbyRules {
    private static final int FOOD_LEVEL = 20;
    private static final float SATURATION_LEVEL = 5.0F;

    private LobbyRules() {}

    public static void apply(MinecraftServer server) {
        server.setPvpEnabled(false);
        server.getGameRules().get(GameRules.FALL_DAMAGE).set(false, server);
    }

    public static void lockFood(ServerPlayerEntity player) {
        var hunger = player.getHungerManager();
        hunger.setFoodLevel(FOOD_LEVEL);
        hunger.setSaturationLevel(SATURATION_LEVEL);
    }
}
