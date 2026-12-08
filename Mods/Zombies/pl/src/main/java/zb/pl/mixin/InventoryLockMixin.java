package zb.pl.mixin;

import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CreativeInventoryActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.Zombies;

/** Keep the held kit immutable while the match inventory lock is active. */
@Mixin(ServerPlayNetworkHandler.class)
abstract class InventoryLockMixin {
    private static final String CHECK_THREAD = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread("
            + "Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;"
            + "Lnet/minecraft/server/world/ServerWorld;)V";
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onPlayerAction", at = @At(value = "INVOKE", target = CHECK_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void zb$keepHeldKit(PlayerActionC2SPacket packet, CallbackInfo ci) {
        var map = Zombies.map();
        if (map == null) return;
        boolean locked = map.inventoryLocked(player);
        switch (packet.getAction()) {
            case DROP_ITEM, DROP_ALL_ITEMS -> {
                if (!locked && !map.preventDrop(player, player.getMainHandStack())) return;
                map.dropAction(player);
                player.currentScreenHandler.syncState();
                ci.cancel();
            }
            case SWAP_ITEM_WITH_OFFHAND -> {
                if (!locked) return;
                map.swapAction(player);
                player.currentScreenHandler.syncState();
                ci.cancel();
            }
            default -> { }
        }
    }

    @Inject(method = "onClickSlot", at = @At(value = "INVOKE", target = CHECK_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void zb$keepPlayerSlots(ClickSlotC2SPacket packet, CallbackInfo ci) {
        var map = Zombies.map();
        var screen = player.currentScreenHandler;
        if (map == null || screen.syncId != packet.syncId()) return;
        if (screen == player.playerScreenHandler && map.inventoryLocked(player)) {
            screen.syncState();
            ci.cancel();
            return;
        }
        // A screen slot number is not a PlayerInventory index (also true for the player screen).
        int slot = packet.slot();
        boolean droppingSlot = packet.actionType() == SlotActionType.THROW && slot >= 0 && slot < screen.slots.size();
        boolean droppingCursor = packet.actionType() == SlotActionType.PICKUP && slot == -999;
        if ((droppingSlot && map.preventDrop(player, screen.getSlot(slot).getStack()))
                || (droppingCursor && map.preventDrop(player, screen.getCursorStack()))) {
            screen.syncState();
            ci.cancel();
        }
    }

    @Inject(method = "onCreativeInventoryAction", at = @At(value = "INVOKE", target = CHECK_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void zb$keepCreativeGuns(CreativeInventoryActionC2SPacket packet, CallbackInfo ci) {
        var map = Zombies.map();
        if (map == null || !player.isCreative()) return;
        var inventoryScreen = player.playerScreenHandler;
        int slot = packet.slot();
        boolean protectedIncoming = map.preventDrop(player, packet.stack());
        // Creative can report an empty slot separately from dropping a copy of the old stack.
        // Reserve gun writes for the kit system, but leave all unrelated creative slots alone.
        boolean replacingGun = slot >= 0 && slot < inventoryScreen.slots.size()
                && map.preventDrop(player, inventoryScreen.getSlot(slot).getStack())
                && !ItemStack.areEqual(inventoryScreen.getSlot(slot).getStack(), packet.stack());
        if (protectedIncoming || replacingGun) {
            inventoryScreen.syncState();
            ci.cancel();
        }
    }
}
