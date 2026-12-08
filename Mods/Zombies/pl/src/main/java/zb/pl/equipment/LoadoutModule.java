package zb.pl.equipment;

import zb.pl.equipment.EquipmentItems;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import zb.pl.weapon.KnifeModule;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;

public final class LoadoutModule {
    private static final String WEAPON_SLOT_MARKER = "zb.pl.weapon_slot";
    private static final String SKILL_SLOT_MARKER = "zb.pl.skill_slot";
    private static final String EXIT_MARKER = "zb.pl.waiting_exit";
    public static final String BOOK_COMMAND = "plbook";

    public void waiting(ServerPlayerEntity player) {
        var inventory = player.getInventory();
        inventory.clear();
        inventory.setStack(0, book());
        var exit = EquipmentItems.modeled(EquipmentItems.named(Items.CARROT_ON_A_STICK,
                "zb.waitlobby.quit.name", "zb.waitlobby.quit.lore.0"), "red_bed");
        NbtCompound data = new NbtCompound();
        data.putBoolean(EXIT_MARKER, true);
        exit.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        inventory.setStack(8, exit);
    }

    public void combat(ServerPlayerEntity player) {
        var inventory = player.getInventory();
        inventory.clear();
        inventory.setStack(0, KnifeModule.item());
        for (int slot = 2; slot <= 3; slot++) {
            inventory.setStack(slot, weaponSlot(slot));
        }
        var skill = EquipmentItems.named(Items.GRAY_DYE, "zb.item.skill_slot.name.1",
                "zb.item.skill_slot.0", "zb.item.skill_slot.1");
        var data = new NbtCompound();
        data.putBoolean(SKILL_SLOT_MARKER, true);
        skill.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        inventory.setStack(4, skill);
        for (int slot = 6; slot <= 8; slot++) {
            inventory.setStack(slot, perkSlot(slot));
        }
    }

    public static ItemStack perkSlot(int slot) {
        return EquipmentItems.named(Items.GRAY_DYE, "zb.item.perk_slot.name." + (slot - 5), "zb.item.perk_slot.lab_lore.0");
    }

    public static int firstEmptyWeaponSlot(ServerPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            if (isWeaponSlot(player.getInventory().getStack(slot))) return slot;
        }
        return -1;
    }

    public static int firstEmptySkillSlot(ServerPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            var data = player.getInventory().getStack(slot).get(DataComponentTypes.CUSTOM_DATA);
            if (data != null && data.copyNbt().getBoolean(SKILL_SLOT_MARKER, false)) return slot;
        }
        return -1;
    }

    public static boolean isWeaponSlot(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(WEAPON_SLOT_MARKER, false);
    }

    public static void restoreWeaponSlot(ServerPlayerEntity player, int slot) {
        player.getInventory().setStack(slot, weaponSlot(slot));
    }

    private static ItemStack weaponSlot(int slot) {
        var stack = EquipmentItems.named(Items.LIGHT_GRAY_DYE, "zb.item.weapon_slot.name." + slot,
                "zb.item.weapon_slot.lore.0", "zb.item.weapon_slot.lore.1");
        NbtCompound data = new NbtCompound();
        data.putBoolean(WEAPON_SLOT_MARKER, true);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        return stack;
    }

    public void restoreBook(ServerPlayerEntity player) {
        player.getInventory().setStack(0, book());
    }

    public boolean isExit(ItemStack item) {
        var data = item.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(EXIT_MARKER, false);
    }

    private static ItemStack book() {
        var book = EquipmentItems.named(Items.WRITTEN_BOOK, "zb.waitlobby.introduce_book.name");
        List<RawFilteredPair<Text>> pages = new ArrayList<>();
        for (int pageNumber = 1; pageNumber <= 2; pageNumber++) {
            String key = "zb.waitlobby.introduce_book.text.page" + pageNumber + ".";
            MutableText page = Text.empty();
            for (int line = 0; line <= 10; line++) page.append(Text.translatable(key + line));
            page.append(bookLink(key + 11, new ClickEvent.RunCommand("/" + BOOK_COMMAND)));
            page.append(bookLink(key + 12, new ClickEvent.ChangePage(3 - pageNumber)));
            pages.add(RawFilteredPair.of(page));
        }
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(
                RawFilteredPair.of("§7Zombie§r"), "§7Function House§r", 0, pages, true));
        return book;
    }

    private static Text bookLink(String key, ClickEvent click) {
        return Text.translatable(key).styled(style -> style.withClickEvent(click)
                .withHoverEvent(new HoverEvent.ShowText(Text.translatable(key + ".0"))));
    }
}
