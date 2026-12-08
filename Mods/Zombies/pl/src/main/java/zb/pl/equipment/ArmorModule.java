package zb.pl.equipment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/** Armor level and equipment, separately from purchase UI and health calculation. */
public final class ArmorModule {
    private final Map<UUID, ArmorGrade> levels = new HashMap<>();

    public ArmorGrade grade(UUID player) { return levels.getOrDefault(player, ArmorGrade.NONE); }

    public void set(ServerPlayerEntity player, ArmorGrade grade) {
        for (int index = 0; index < ArmorGrade.SLOTS.size(); index++) {
            var item = grade.item(index);
            var stack = new ItemStack(item);
            if (!stack.isEmpty()) {
                stack.set(DataComponentTypes.ITEM_NAME, Text.translatable("zb.inventory.armor." + Registries.ITEM.getId(item).getPath()));
                var original = stack.get(DataComponentTypes.EQUIPPABLE);
                stack.set(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(original.slot())
                        .model(original.assetId().orElseThrow())
                        .equipSound(RegistryEntry.of(SoundEvents.INTENTIONALLY_EMPTY))
                        // Original map hits bypass vanilla armor wear. PL accounts for the armor separately.
                        .damageOnHurt(false)
                        .build());
                stack.addEnchantment(player.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT)
                        .getOrThrow(Enchantments.BINDING_CURSE), 1);
                stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
                stack.set(DataComponentTypes.TOOLTIP_DISPLAY,
                        TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.ENCHANTMENTS, true));
            }
            player.equipStack(ArmorGrade.SLOTS.get(index), stack);
        }
        levels.put(player.getUuid(), grade);
    }

    public void clear() { levels.clear(); }
}
