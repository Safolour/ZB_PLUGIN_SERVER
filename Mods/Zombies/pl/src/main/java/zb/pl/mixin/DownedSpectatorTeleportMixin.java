package zb.pl.mixin;

import net.minecraft.network.packet.c2s.play.SpectatorTeleportC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.player.DownedCamera;

@Mixin(ServerPlayNetworkHandler.class)
abstract class DownedSpectatorTeleportMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onSpectatorTeleport", at = @At("HEAD"), cancellable = true)
    private void zb$keepDownedPosition(SpectatorTeleportC2SPacket packet, CallbackInfo ci) {
        if (((DownedCamera) player).zb$cameraLocked()) ci.cancel();
    }
}
