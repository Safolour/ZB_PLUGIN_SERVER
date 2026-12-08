package zb.lib.mixin;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ContextChain;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zb.lib.command.PrivilegedCommands;

@Mixin(CommandManager.class)
abstract class CommandPermissionMixin {
    @Inject(method = "checkCommand", at = @At("RETURN"))
    private static void zombies$privilegedCommand(ParseResults<ServerCommandSource> parsed, String command,
                                                  ServerCommandSource source, CallbackInfoReturnable<ContextChain<ServerCommandSource>> result) {
        if (result.getReturnValue() != null) PrivilegedCommands.inspect(parsed.getContext(), command);
    }
}
