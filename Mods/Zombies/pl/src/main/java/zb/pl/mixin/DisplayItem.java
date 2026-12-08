package zb.pl.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.ItemDisplayEntity.class)
public interface DisplayItem {
    @Invoker("setItemStack") void zb$item(ItemStack item);
    @Invoker("setItemDisplayContext") void zb$itemContext(ItemDisplayContext context);
}
