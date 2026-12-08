package zb.pl.mixin;

import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zb.pl.Zombies;

/** Room-local permission level 2, with existing explicit operator permissions preserved. */
@Mixin(ServerPlayerEntity.class)
abstract class CheatPermissionsMixin {
    @Inject(method = "getPermissionLevel", at = @At("RETURN"), cancellable = true)
    private void zombies$roomAdmin(CallbackInfoReturnable<Integer> result) {
        int vanilla = result.getReturnValueI();
        int level = Zombies.roomPermissionLevel(vanilla);
        if (level != vanilla) result.setReturnValue(level);
    }
}
