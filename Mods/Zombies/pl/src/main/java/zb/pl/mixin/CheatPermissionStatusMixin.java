package zb.pl.mixin;

import net.minecraft.server.PlayerManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import zb.pl.Zombies;

/** Use the same room-local permission for vanilla client status and server command checks. */
@Mixin(PlayerManager.class)
abstract class CheatPermissionStatusMixin {
    @ModifyVariable(method = "sendCommandTree(Lnet/minecraft/server/network/ServerPlayerEntity;I)V",
            at = @At("HEAD"), argsOnly = true)
    private int zb$syncRoomPermission(int level) {
        return Zombies.roomPermissionLevel(level);
    }
}
