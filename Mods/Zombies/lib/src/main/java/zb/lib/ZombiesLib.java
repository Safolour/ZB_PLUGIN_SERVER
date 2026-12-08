package zb.lib;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.sound.SoundCategory;
import zb.lib.chat.ChatCommands;
import zb.lib.chat.SocialNetwork;

public final class ZombiesLib implements ModInitializer {
    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> ChatCommands.register(dispatcher));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                handler.sendPacket(new StopSoundS2CPacket(null, SoundCategory.MUSIC)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
            var social = SocialNetwork.get(server);
            if (social != null) social.disconnected(handler.player);
        }));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var social = SocialNetwork.get(server);
            if (social != null) social.tick();
        });
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, player, parameters) -> {
            var social = SocialNetwork.get(player.getWorld().getServer());
            return social == null || social.acceptChat(player, message.getSignedContent());
        });
    }
}
