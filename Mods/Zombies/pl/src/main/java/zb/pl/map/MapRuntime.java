package zb.pl.map;

import java.util.Optional;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Hooks shared by the server integration. A map registers its own gameplay events. */
public interface MapRuntime {
    void register();

    default boolean announcesAdmission() { return false; }
    default void leftClick(ServerPlayerEntity player) {}
    default void dropAction(ServerPlayerEntity player) {}
    default boolean preventDrop(ServerPlayerEntity player, ItemStack stack) { return false; }
    default void swapAction(ServerPlayerEntity player) {}
    default boolean allowsMobTarget(ServerPlayerEntity player) { return true; }
    default boolean inventoryLocked(ServerPlayerEntity player) { return false; }
    default boolean acceptNativeDamage(ServerPlayerEntity player, DamageSource source, float amount) { return false; }
    default boolean customClick(ServerPlayerEntity player, Identifier id, Optional<NbtElement> payload) { return false; }
}
