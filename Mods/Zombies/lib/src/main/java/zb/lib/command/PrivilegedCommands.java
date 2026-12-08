package zb.lib.command;

import com.mojang.brigadier.context.CommandContextBuilder;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.command.ServerCommandSource;

@FunctionalInterface
public interface PrivilegedCommands {
    Event<PrivilegedCommands> EVENT = EventFactory.createArrayBacked(PrivilegedCommands.class,
            listeners -> (source, command) -> {
                for (var listener : listeners) listener.beforeExecution(source, command);
            });

    void beforeExecution(ServerCommandSource source, String command);

    static void inspect(CommandContextBuilder<ServerCommandSource> parsed, String command) {
        var source = parsed.getSource();
        if (!source.hasPermissionLevel(1)) return;
        var ordinary = source.withLevel(0);
        for (var part = parsed; part != null; part = part.getChild()) {
            for (var node : part.getNodes()) {
                if (!node.getNode().canUse(ordinary)) {
                    EVENT.invoker().beforeExecution(source, command);
                    return;
                }
            }
        }
    }
}
