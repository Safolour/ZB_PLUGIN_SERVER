package zb.pl.equipment;

import java.util.List;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** PL's original armor progression through the complete diamond set. */
public enum ArmorGrade {
    NONE(0, 0, 0, Items.AIR, 0, 0, 0, 0),
    LEATHER(500, 7, 0, Items.LEATHER_CHESTPLATE, 2, 4, 3, 1),
    GOLD(1000, 11, 0, Items.GOLDEN_CHESTPLATE, 6, 8, 7, 5),
    IRON(2500, 15, 0, Items.IRON_CHESTPLATE, 10, 12, 11, 9),
    DIAMOND_BOOTS(5000, 16, 2, Items.DIAMOND_BOOTS, 10, 12, 11, 13),
    DIAMOND_HELMET(10000, 17, 4, Items.DIAMOND_HELMET, 14, 12, 11, 13),
    DIAMOND_LEGGINGS(25000, 18, 6, Items.DIAMOND_LEGGINGS, 14, 12, 15, 13),
    DIAMOND(50000, 20, 8, Items.DIAMOND_CHESTPLATE, 14, 16, 15, 13);

    public static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final Item[] ITEMS = {Items.AIR, Items.LEATHER_BOOTS, Items.LEATHER_HELMET,
            Items.LEATHER_LEGGINGS, Items.LEATHER_CHESTPLATE, Items.GOLDEN_BOOTS, Items.GOLDEN_HELMET,
            Items.GOLDEN_LEGGINGS, Items.GOLDEN_CHESTPLATE, Items.IRON_BOOTS, Items.IRON_HELMET, Items.IRON_LEGGINGS,
            Items.IRON_CHESTPLATE, Items.DIAMOND_BOOTS, Items.DIAMOND_HELMET, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE};

    private final int price, armor, toughness;
    private final Item icon;
    private final int[] pieces;

    ArmorGrade(int price, int armor, int toughness, Item icon, int head, int chest, int legs, int feet) {
        this.price = price;
        this.armor = armor;
        this.toughness = toughness;
        this.icon = icon;
        this.pieces = new int[]{head, chest, legs, feet};
    }

    public ArmorGrade next() { return this == DIAMOND ? null : values()[ordinal() + 1]; }
    public int price() { return price; }
    public int armor() { return armor; }
    public int toughness() { return toughness; }
    public Item icon() { return icon; }
    public int piece(int index) { return pieces[index]; }
    public Item item(int index) { return ITEMS[piece(index)]; }
}
