package zb.pl.mixin;

import net.minecraft.network.packet.c2s.common.CustomClickActionC2SPacket;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.Zombies;

/** Pass custom actions to the selected map on the server thread. */
@Mixin(ServerCommonNetworkHandler.class)
abstract class CustomClickMixin {
    @Inject(method = "onCustomClickAction", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;"
            + "handleCustomClickAction(Lnet/minecraft/util/Identifier;Ljava/util/Optional;)V"), cancellable = true)
    private void zb$customClick(CustomClickActionC2SPacket packet, CallbackInfo ci) {
        var map = Zombies.map();
        if (map != null && (Object) this instanceof ServerPlayNetworkHandler play
                && map.customClick(play.getPlayer(), packet.id(), packet.payload())) {
            ci.cancel();
        }
    }
}
