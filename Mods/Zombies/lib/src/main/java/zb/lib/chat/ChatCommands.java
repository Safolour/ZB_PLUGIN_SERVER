package zb.lib.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.server.command.ServerCommandSource;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class ChatCommands {
    private ChatCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("replyto").requires(ServerCommandSource::isExecutedByPlayer)
                .then(literal("LOCAL").then(argument("id", LongArgumentType.longArg(1)).executes(context ->
                        network(context.getSource()).selectReply(context.getSource().getPlayerOrThrow(), LongArgumentType.getLong(context, "id"))))));
        var prefix = literal("chatprefix").requires(ServerCommandSource::isExecutedByPlayer)
                .executes(c -> network(c.getSource()).prefixInfo(c.getSource().getPlayerOrThrow()))
                .then(argument("value", StringArgumentType.greedyString()).executes(c -> set(ChatStore.Setting.FIRST, c)))
                .then(literal("clear").executes(c -> network(c.getSource()).clearPrefix(c.getSource().getPlayerOrThrow())))
                .then(literal("info").executes(c -> network(c.getSource()).prefixInfo(c.getSource().getPlayerOrThrow())))
                .then(literal("save").executes(c -> network(c.getSource()).saved(c.getSource().getPlayerOrThrow())));
        addSetting(prefix, "first", ChatStore.Setting.FIRST, true);
        addSetting(prefix, "second", ChatStore.Setting.SECOND, true);
        addSetting(prefix, "format", ChatStore.Setting.PREFIX_FORMAT, true);
        addSetting(prefix, "color", ChatStore.Setting.PREFIX_COLOR, true);
        dispatcher.register(prefix);
        var chat = literal("chatset").requires(ServerCommandSource::isExecutedByPlayer)
                .executes(c -> network(c.getSource()).help(c.getSource().getPlayerOrThrow()))
                .then(literal("cancel").executes(c -> network(c.getSource()).cancelReply(c.getSource().getPlayerOrThrow())));
        addSetting(chat, "format", ChatStore.Setting.BODY_FORMAT, false);
        addSetting(chat, "color", ChatStore.Setting.BODY_COLOR, false);
        dispatcher.register(chat);
    }

    private static void addSetting(LiteralArgumentBuilder<ServerCommandSource> root, String part,
                                   ChatStore.Setting setting, boolean prefix) {
        root.then(literal(part).executes(c -> prefix ? network(c.getSource()).prefixInfo(c.getSource().getPlayerOrThrow())
                : network(c.getSource()).help(c.getSource().getPlayerOrThrow()))
                .then(argument("value", StringArgumentType.greedyString()).executes(c -> set(setting, c))));
    }

    private static int set(ChatStore.Setting setting, com.mojang.brigadier.context.CommandContext<ServerCommandSource> c)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return network(c.getSource()).setting(c.getSource().getPlayerOrThrow(), setting, StringArgumentType.getString(c, "value"));
    }

    private static SocialNetwork network(ServerCommandSource source) { return SocialNetwork.get(source.getServer()); }
}
