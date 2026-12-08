package zb.lib.mixin;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zb.lib.chat.SocialNetwork;

@Mixin(ServerPlayerEntity.class)
abstract class TabNameMixin {
    @Inject(method = "getPlayerListName", at = @At("RETURN"), cancellable = true)
    private void zombies$tabName(CallbackInfoReturnable<Text> result) {
        var player = (ServerPlayerEntity) (Object) this;
        var network = SocialNetwork.get(player.getWorld().getServer());
        if (network == null) return;
        var name = network.tab().localDisplayName(player.getGameProfile().getName());
        if (name != null) result.setReturnValue(name);
    }
}
