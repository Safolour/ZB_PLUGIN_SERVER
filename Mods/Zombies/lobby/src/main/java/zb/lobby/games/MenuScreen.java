package zb.lobby.games;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.ServerTask;
import net.minecraft.server.network.ServerPlayerEntity;

/** A vanilla inventory view whose buttons cannot be moved into a player inventory. */
final class MenuScreen extends GenericContainerScreenHandler {
    private final SimpleInventory icons;
    private final Map<Integer, Consumer<ServerPlayerEntity>> buttons = new HashMap<>();
    private Runnable refresh = () -> {};

    MenuScreen(int syncId, PlayerInventory player, int rows) {
        this(syncId, player, rows, new SimpleInventory(rows * 9));
    }

    private MenuScreen(int syncId, PlayerInventory player, int rows, SimpleInventory icons) {
        super(rows == 3 ? ScreenHandlerType.GENERIC_9X3 : ScreenHandlerType.GENERIC_9X6, syncId, player, icons, rows);
        this.icons = icons;
    }

    int size() { return icons.size(); }

    void render(Map<Integer, Button> content) {
        buttons.clear();
        for (int index = 0; index < size(); index++) {
            Button button = content.get(index);
            ItemStack display = button == null ? ItemStack.EMPTY : button.icon();
            if (!ItemStack.areEqual(icons.getStack(index), display)) {
                icons.setStack(index, display);
            }
            if (button != null && button.action() != null) {
                buttons.put(index, button.action());
            }
        }
    }

    void onRefresh(Runnable refresh) { this.refresh = refresh; }

    void refresh() { refresh.run(); }

    @Override
    public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity viewer)) {
            return;
        }
        boolean pickup = type == SlotActionType.PICKUP && (button == 0 || button == 1);
        Consumer<ServerPlayerEntity> action = pickup ? buttons.get(slot) : null;
        var server = viewer.getWorld().getServer();
        // Finish the vanilla click before opening another screen or correcting predicted inventory changes.
        server.send(new ServerTask(server.getTicks(), () -> {
            if (viewer.currentScreenHandler != this) {
                return;
            }
            if (action != null && buttons.get(slot) == action) {
                action.accept(viewer);
            }
            if (viewer.currentScreenHandler == this) {
                syncState();
            }
        }));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }

    record Button(ItemStack icon, Consumer<ServerPlayerEntity> action) {}
}
