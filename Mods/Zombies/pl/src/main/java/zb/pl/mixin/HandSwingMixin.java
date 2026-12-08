package zb.pl.mixin;

import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.Zombies;

@Mixin(ServerPlayNetworkHandler.class)
abstract class HandSwingMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onHandSwing", at = @At("TAIL"))
    private void zb$reloadFromSwing(HandSwingC2SPacket packet, CallbackInfo ci) {
        var map = Zombies.map();
        if (map != null && packet.getHand() == Hand.MAIN_HAND) map.leftClick(player);
    }
}
