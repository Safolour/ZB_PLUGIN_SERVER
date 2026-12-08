package zb.pl.weapon;

import zb.pl.weapon.KnifeModule;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Unit;
import zb.pl.equipment.EquipmentItems;

/** Puncher replaces the melee slot and adds a timed multi-target knockback strike. */
public final class Puncher {
    private static final String KEY = "zb.pl.puncher";
    private static final int PUSH = 750;
    private final GunModule targets;
    private final Map<UUID, Integer> cooldowns = new HashMap<>();
    private final Map<UUID, Boolean> unlocked = new HashMap<>();

    public Puncher(GunModule targets) { this.targets = targets; }

    public int grant(ServerPlayerEntity player) {
        int replace = -1;
        for (int slot = 0; slot < 9; slot++) {
            var item = player.getInventory().getStack(slot);
            if (kind(item) != 0) return 13;
            if (KnifeModule.isKnife(item)) replace = slot;
        }
        if (replace < 0) replace = player.getInventory().getSelectedSlot();
        player.getInventory().setStack(replace, create(unlocked.getOrDefault(player.getUuid(), false)));
        return 0;
    }

    public void equipSelected(ServerPlayerEntity player, boolean upgraded) {
        player.getInventory().setStack(player.getInventory().getSelectedSlot(), create(upgraded));
    }

    public boolean held(ServerPlayerEntity player) { return kind(player.getMainHandStack()) != 0; }
    public boolean upgraded(ServerPlayerEntity player) { return kind(player.getMainHandStack()) == 2; }

    public void upgrade(ServerPlayerEntity player) {
        if (!held(player) || upgraded(player)) return;
        unlocked.put(player.getUuid(), true);
        player.getInventory().setStack(player.getInventory().getSelectedSlot(), create(true));
    }

    boolean attack(ServerPlayerEntity player, LivingEntity enemy) {
        int type = kind(player.getMainHandStack());
        if (type == 0 || !targets.hittable(enemy)) return false;
        if (cooldowns.containsKey(player.getUuid())) return targets.hitMelee(player, enemy, true, 0);
        int limit = type == 2 ? 5 : 3;
        var affected = targets.targets(player.getWorld(), enemy.getPos(), 3).stream().limit(limit).toList();
        boolean hit = false;
        for (var victim : affected) hit |= targets.hitMelee(player, victim, true, PUSH);
        if (hit) cooldowns.put(player.getUuid(), type == 2 ? 60 : 100);
        return hit;
    }

    public void tick() {
        cooldowns.replaceAll((id, ticks) -> ticks - 1);
        cooldowns.values().removeIf(ticks -> ticks <= 0);
    }

    public void clear() {
        cooldowns.clear();
        unlocked.clear();
    }

    private static int kind(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data == null ? 0 : data.copyNbt().getInt(KEY, 0);
    }

    private static ItemStack create(boolean ultimate) {
        String key = ultimate ? "zb.item.melee.ultimatepuncher" : "zb.item.melee.puncher";
        var item = EquipmentItems.modeled(EquipmentItems.named(Items.STICK, key + ".name"), "diamond_axe");
        var lore = new LoreComponent(java.util.List.of(Text.translatable(key + ".lore.0"), Text.translatable(key + ".lore.1"),
                Text.translatable(key + ".lore.2"), Text.empty(), Text.translatable("zb.item.melee.0", stat("3", "5", "", ultimate)),
                Text.translatable("zb.item.melee.1", stat("5.0", "3.0", "s", ultimate))));
        item.set(DataComponentTypes.LORE, lore);
        item.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        if (ultimate) EquipmentItems.enchantedAppearance(item);
        NbtCompound data = new NbtCompound();
        data.putInt(KEY, ultimate ? 2 : 1);
        item.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        return item;
    }

    private static Text stat(String base, String upgraded, String suffix, boolean ultimate) {
        String number = ultimate ? "§8" + base + " ➜ §a" + upgraded : "§a" + base;
        return Text.literal(number + suffix + "§r");
    }
}
