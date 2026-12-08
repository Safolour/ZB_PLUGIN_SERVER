package zb.lobby.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.function.Supplier;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import zb.lobby.scoreboard.LeaderboardModule;
import zb.lib.settings.PlayerSettings;
import zb.lobby.settings.SettingsModule;
import zb.lobby.spawn.SpawnModule;

/** Registers the commands available on the lobby server. */
public final class CommandModule {
    private final SpawnModule spawn;
    private final Supplier<SettingsModule> settings;
    private final Supplier<LeaderboardModule> leaderboard;

    public CommandModule(SpawnModule spawn, Supplier<SettingsModule> settings, Supplier<LeaderboardModule> leaderboard) {
        this.spawn = spawn;
        this.settings = settings;
        this.leaderboard = leaderboard;
    }

    public void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("l").requires(ServerCommandSource::isExecutedByPlayer)
                .executes(this::returnToSpawn));
        dispatcher.register(CommandManager.literal("lobby").requires(ServerCommandSource::isExecutedByPlayer)
                .executes(this::returnToSpawn)
                .then(CommandManager.literal("leaderboard")
                        .then(CommandManager.argument("token", StringArgumentType.word())
                                .then(CommandManager.argument("choice", StringArgumentType.word())
                                        .executes(this::chooseLeaderboard)))));
        LiteralArgumentBuilder<ServerCommandSource> setting = CommandManager.literal("setting")
                .requires(ServerCommandSource::isExecutedByPlayer)
                .executes(context -> settings.get().open(context.getSource().getPlayerOrThrow()));
        for (PlayerSettings.Key key : PlayerSettings.Key.values()) {
            LiteralArgumentBuilder<ServerCommandSource> category = CommandManager.literal(key.id());
            for (String option : key.options()) {
                category.then(CommandManager.literal(option).executes(context ->
                        settings.get().set(context.getSource().getPlayerOrThrow(), key, option)));
            }
            setting.then(category);
        }
        dispatcher.register(setting);
    }

    private int chooseLeaderboard(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        return leaderboard.get().choose(context.getSource().getPlayerOrThrow(),
                StringArgumentType.getString(context, "token"), StringArgumentType.getString(context, "choice"));
    }

    private int returnToSpawn(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayerOrThrow();
        leaderboard.get().disconnect(player.getUuid());
        return spawn.teleport(source.getServer(), player) ? 1 : 0;
    }
}
