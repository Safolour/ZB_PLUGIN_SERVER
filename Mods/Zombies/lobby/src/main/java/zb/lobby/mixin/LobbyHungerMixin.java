package zb.lobby.mixin;

import net.minecraft.entity.player.HungerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.lobby.rules.LobbyRules;

@Mixin(HungerManager.class)
abstract class LobbyHungerMixin {
    @Shadow private float exhaustion;

    @Inject(method = "update", at = @At("HEAD"))
    private void zb$lockFood(ServerPlayerEntity player, CallbackInfo callback) {
        // Reset before vanilla spends exhaustion so regeneration and health sync use the locked values.
        exhaustion = 0.0F;
        LobbyRules.lockFood(player);
    }
}
