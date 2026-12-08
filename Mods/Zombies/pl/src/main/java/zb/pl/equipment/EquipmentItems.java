package zb.pl.equipment;

import java.util.Arrays;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class EquipmentItems {
    private EquipmentItems() {}

    public static ItemStack named(Item item, String key, String... lore) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(key));
        if (lore.length != 0) {
            stack.set(DataComponentTypes.LORE, new LoreComponent(Arrays.stream(lore).<Text>map(Text::translatable).toList()));
        }
        return stack;
    }

    /** The authored hidden enchantment also supplies the aqua default item-name color. */
    public static void enchantedAppearance(ItemStack stack) {
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponentTypes.RARITY, Rarity.RARE);
    }

    public static ItemStack modeled(ItemStack stack, String model) {
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of(model));
        return stack;
    }
}
