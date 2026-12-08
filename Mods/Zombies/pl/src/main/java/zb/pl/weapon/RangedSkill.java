package zb.pl.weapon;

import java.util.ArrayList;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import zb.pl.equipment.EquipmentItems;

public enum RangedSkill {
    HEAL("heal", "golden_apple", 600), LIGHTNING_ROD("lightningrod", "blaze_rod", 400),
    GYROKINETIC_WAND("gyrokineticwand", "blaze_rod", 600), ECHO("echo", "echo_shard", 0);

    private static final String TAG = "zb.pl.skill";
    private final String id, model;
    private final int cooldown;

    RangedSkill(String id, String model, int cooldown) {
        this.id = id;
        this.model = model;
        this.cooldown = cooldown;
    }

    public static RangedSkill named(String id) {
        for (var value : values()) if (value.id.equals(id)) return value;
        return null;
    }

    public static RangedSkill of(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data == null ? null : named(data.copyNbt().getString(TAG, ""));
    }

    public String id() { return id; }
    public int cooldown() { return cooldown; }

    public ItemStack item() {
        var stack = EquipmentItems.modeled(EquipmentItems.named(Items.CARROT_ON_A_STICK, "zb.item.skill." + id + ".name"), model);
        stack.set(DataComponentTypes.MAX_DAMAGE, 10000);
        mark(stack);
        var lore = new ArrayList<Text>();
        String key = "zb.item.skill." + id + ".lore.";
        switch (this) {
            case HEAL -> {
                lore.add(Text.translatable(key + "0", green("16")));
                lore.add(Text.translatable(key + "1", green("8")));
            }
            case LIGHTNING_ROD -> {
                lore.add(Text.translatable(key + "0", green("80.0")));
                lore.add(Text.translatable(key + "1", green("80.0")));
                lore.add(Text.translatable(key + "2"));
            }
            case GYROKINETIC_WAND, ECHO -> {
                lore.add(Text.translatable(key + "0"));
                lore.add(Text.translatable(key + "1"));
            }
        }
        lore.add(Text.empty());
        lore.add(Text.translatable(this == ECHO ? key + "3" : "zb.item.skill.0"));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return stack;
    }

    public void displayCooldown(ItemStack stack, int ticks) {
        int seconds = ticks == 0 ? 1 : ticks / 20 + 1;
        if (stack.getCount() == seconds && Identifier.of(ticks == 0 ? model : "gray_dye").equals(stack.get(DataComponentTypes.ITEM_MODEL))) return;
        stack.setCount(seconds);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of(ticks == 0 ? model : "gray_dye"));
        var previous = stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT);
        var lines = new ArrayList<>(previous.lines());
        if (lines.isEmpty()) return;
        lines.set(lines.size() - 1, ticks == 0 ? Text.translatable("zb.item.skill.0")
                : Text.translatable("zb.item.skill.0_0", Text.literal("§c" + seconds + "§r")));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lines));
    }

    public ItemStack copyGun(ItemStack stack) {
        var copy = stack.copy();
        copy.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("zb.item.skill.echo.name.0", stack.getName()));
        var lore = new ArrayList<Text>();
        lore.add(Text.translatable("zb.item.skill.echo.lore.0"));
        lore.add(Text.translatable("zb.item.skill.echo.lore.1"));
        lore.add(Text.empty());
        lore.addAll(stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT).lines());
        copy.set(DataComponentTypes.LORE, new LoreComponent(lore));
        mark(copy);
        return copy;
    }

    private void mark(ItemStack stack) {
        NbtCompound data = new NbtCompound();
        data.putString(TAG, id);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
    }

    private static Text green(String value) { return Text.literal("§a" + value + "§r"); }
}
