package zb.lobby.games;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.text.Text;
import org.junit.jupiter.api.Test;
import zb.lib.games.GameDirectory;

class GameMenuModuleTest {
    @Test
    void mapsRoomCreationStagesToExistingResourcePackKeys() {
        assertEquals(Text.translatable("zb.lobby.games.create.progress.copying"),
                GameCreationProgressText.of(
                        new GameDirectory.CreationProgress(GameDirectory.CreationStage.COPYING_MAP, null)));
        assertEquals(Text.translatable("zb.lobby.games.create.progress.starting", "PL #2"),
                GameCreationProgressText.of(
                        new GameDirectory.CreationProgress(GameDirectory.CreationStage.STARTING_SERVER, "PL #2")));
    }
}
