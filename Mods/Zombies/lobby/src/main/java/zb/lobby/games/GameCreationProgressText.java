package zb.lobby.games;

import net.minecraft.text.Text;
import zb.lib.games.GameDirectory;

/** Maps room lifecycle stages to the existing localized progress messages. */
final class GameCreationProgressText {
    private GameCreationProgressText() {}

    static Text of(GameDirectory.CreationProgress progress) {
        return switch (progress.stage()) {
            case COPYING_MAP -> Text.translatable("zb.lobby.games.create.progress.copying");
            case STARTING_SERVER -> Text.translatable("zb.lobby.games.create.progress.starting", progress.serverName());
        };
    }
}
