package zb.pl.map.firelord;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.Optional;
import zb.pl.presentation.ActorVisibility;
import zb.pl.mob.MobHealthView;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/** Shared vanilla bodies for the Firelord's authored fighters. */
final class FirelordEquipment {
    private FirelordEquipment() {}

    static ItemStack dye(Item item, int color, ArmorTrim trim) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color));
        if (trim != null) stack.set(DataComponentTypes.TRIM, trim);
        return stack;
    }

    static ItemStack head(String skin) {
        var head = new ItemStack(net.minecraft.item.Items.PLAYER_HEAD);
        var profile = new PropertyMap();
        profile.put("textures", new Property("textures", skin));
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), profile));
        return head;
    }

    static ItemStack cosmeticWeapon(Item item) {
        var weapon = new ItemStack(item);
        weapon.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        return weapon;
    }

    static void setup(MobEntity mob, Vec3d at, int healthTenths, int attack, double movement, Text name) {
        mob.setPosition(at);
        mob.setPersistent();
        ActorVisibility.setCombatName(mob, name);
        mob.setCanPickUpLoot(false);
        MobHealthView.sync(mob, healthTenths, healthTenths);
        mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(attack);
        mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(movement);
        for (var slot : EquipmentSlot.values()) mob.setEquipmentDropChance(slot, 0);
    }
}
