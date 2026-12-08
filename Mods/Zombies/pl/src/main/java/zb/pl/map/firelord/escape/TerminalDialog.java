package zb.pl.map.firelord.escape;

import java.util.List;
import java.util.Optional;
import net.minecraft.dialog.AfterAction;
import net.minecraft.dialog.DialogActionButtonData;
import net.minecraft.dialog.DialogButtonData;
import net.minecraft.dialog.DialogCommonData;
import net.minecraft.dialog.action.SimpleDialogAction;
import net.minecraft.dialog.body.PlainMessageDialogBody;
import net.minecraft.dialog.type.ServerLinksDialog;
import net.minecraft.network.packet.s2c.common.ClearDialogS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Builds the original clickable text-grid screen with a vanilla dialog. */
final class TerminalDialog {
    private TerminalDialog() {}

    static void show(ServerPlayerEntity player, String token, TerminalPuzzle puzzle) {
        player.openDialog(RegistryEntry.of(create(token, puzzle)));
    }

    static ServerLinksDialog create(String token, TerminalPuzzle puzzle) {
        var mode = puzzle.mode();
        var font = Identifier.ofVanilla("firelord/" + mode.font);
        var grid = Text.literal("                 \n");
        for (int index = 0; index < mode.cells; index++) {
            if (index > 0) grid.append(index % mode.columns == 0 ? "\n\n" : " ");
            var button = Text.literal(puzzle.glyph(index));
            var action = new TerminalInput(token, index + 1).action();
            var color = puzzle.color(index);
            button.styled(style -> {
                var styled = style.withFont(font).withClickEvent(action);
                return color != null ? styled.withColor(color) : styled;
            });
            grid.append(button);
        }
        final int width = PlainMessageDialogBody.DEFAULT_WIDTH;
        var divider = Text.translatable("zb.zombie.firelord.17");
        var body = List.<net.minecraft.dialog.body.DialogBody>of(new PlainMessageDialogBody(Text.literal("\n\n"), width),
                new PlainMessageDialogBody(Text.translatable("zb.zombie.firelord.17." + mode.ordinal()), width),
                new PlainMessageDialogBody(divider, width), new PlainMessageDialogBody(Text.empty(), width),
                new PlainMessageDialogBody(grid, width), new PlainMessageDialogBody(divider, width));
        var data = new DialogCommonData(Text.translatable("zb.zombie.firelord.13"), Optional.empty(), true, false,
                AfterAction.NONE, body, List.of());
        var exit = new DialogActionButtonData(new DialogButtonData(Text.empty(), 1),
                Optional.of(new SimpleDialogAction(new TerminalInput(token, -1).action())));
        return new ServerLinksDialog(data, Optional.of(exit), 2, DialogButtonData.DEFAULT_WIDTH);
    }

    static void close(ServerPlayerEntity player) {
        player.networkHandler.sendPacket(ClearDialogS2CPacket.INSTANCE);
    }

}
