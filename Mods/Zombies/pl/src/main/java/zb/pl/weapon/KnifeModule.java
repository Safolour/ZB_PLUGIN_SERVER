package zb.pl.weapon;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Unit;
import zb.pl.equipment.EquipmentItems;

/** Starting knife, its ten-tick guard, and the movement penalty during a guard. */
public final class KnifeModule {
    private static final String MARKER = "zb.pl.knife";
    private static final String UPGRADED = "zb.pl.knife_upgraded";
    private static final Identifier GUARD_SPEED = Identifier.of("zb_pl", "knife_guard_slow");
    private static final Identifier GUARD_ATTACK = Identifier.of("zb_pl", "knife_guard_damage");
    private final Map<UUID, Integer> guards = new HashMap<>();

    public static ItemStack item() { return item(false); }

    private static ItemStack item(boolean upgraded) {
        String key = upgraded ? "zb.item.melee.ultimateknife" : "zb.item.melee.knife";
        var knife = EquipmentItems.modeled(EquipmentItems.named(Items.STICK, key + ".name", key + ".lore.0", key + ".lore.1"),
                "custom:tools/knife");
        if (upgraded) EquipmentItems.enchantedAppearance(knife);
        knife.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        var data = new NbtCompound();
        data.putBoolean(MARKER, true);
        if (upgraded) data.putBoolean(UPGRADED, true);
        knife.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        return knife;
    }

    public boolean held(ServerPlayerEntity player) { return isKnife(player.getMainHandStack()); }

    public static boolean isKnife(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(MARKER, false);
    }

    public boolean upgraded(ServerPlayerEntity player) {
        var data = player.getMainHandStack().get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(UPGRADED, false);
    }

    public void upgrade(ServerPlayerEntity player) {
        if (!held(player) || upgraded(player)) return;
        clear(player);
        player.getInventory().setStack(player.getInventory().getSelectedSlot(), item(true));
    }

    public boolean guard(ServerPlayerEntity player) {
        if (!held(player)) return false;
        guards.put(player.getUuid(), 10);
        var speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(GUARD_SPEED)) {
            speed.addTemporaryModifier(new EntityAttributeModifier(GUARD_SPEED, -0.7, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        var attack = player.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attack != null && !attack.hasModifier(GUARD_ATTACK)) {
            int suppression = upgraded(player) ? -447010 : -1024;
            attack.addTemporaryModifier(new EntityAttributeModifier(GUARD_ATTACK, suppression, EntityAttributeModifier.Operation.ADD_VALUE));
        }
        return true;
    }

    public boolean guarding(ServerPlayerEntity player) { return guards.containsKey(player.getUuid()) && held(player); }

    public void tick(List<ServerPlayerEntity> players) {
        for (var player : players) {
            Integer remaining = guards.get(player.getUuid());
            if (remaining == null) continue;
            if (remaining <= 1 || !held(player)) clear(player);
            else guards.put(player.getUuid(), remaining - 1);
        }
    }

    public void clear(ServerPlayerEntity player) {
        guards.remove(player.getUuid());
        var speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(GUARD_SPEED);
        var attack = player.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attack != null) attack.removeModifier(GUARD_ATTACK);
    }
}
