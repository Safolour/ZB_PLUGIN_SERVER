package zb.pl.perk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import zb.pl.perk.PerkCatalog.Perk;

/** Owns equipped perks, their switchable levels, and the player stat modifiers. */
public final class PlayerPerks {
    public static final int FIRST_SLOT = 6, LAST_SLOT = 8;
    private static final Identifier HEALTH = Identifier.of("zb_pl", "perk_health");
    private static final Identifier STABILITY = Identifier.of("zb_pl", "perk_no_knockback");
    private final Map<UUID, Integer> switchCooldown = new HashMap<>();
    private final Predicate<ServerPlayerEntity> active;

    public PlayerPerks(Predicate<ServerPlayerEntity> active) { this.active = active; }

    public static ItemStack item(ServerPlayerEntity player, String id) {
        for (int slot = FIRST_SLOT; slot <= LAST_SLOT; slot++) {
            var stack = player.getInventory().getStack(slot);
            var perk = PerkCatalog.held(stack);
            if (perk != null && perk.id().equals(id)) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static boolean has(ServerPlayerEntity player, String id) { return !item(player, id).isEmpty(); }

    /** The original container selector includes the whole main inventory, not equipment. */
    public static boolean carries(ServerPlayerEntity player, String id) {
        var perk = PerkCatalog.named(id);
        if (perk == null) return false;
        var inventory = player.getInventory();
        for (int slot = 0; slot < PlayerInventory.MAIN_SIZE; slot++) {
            if (perk.equals(PerkCatalog.held(inventory.getStack(slot)))) return true;
        }
        return false;
    }

    public static int level(ServerPlayerEntity player, String id) { return PerkCatalog.level(item(player, id)); }

    public static boolean resistantMode(ServerPlayerEntity player) { return PerkCatalog.mode(item(player, "absorptionconversion")); }

    public int free(ServerPlayerEntity player) {
        for (int slot = FIRST_SLOT; slot <= LAST_SLOT; slot++) if (PerkCatalog.held(player.getInventory().getStack(slot)) == null) return slot;
        return -1;
    }

    public int slot(ServerPlayerEntity player, Perk wanted) {
        for (int slot = FIRST_SLOT; slot <= LAST_SLOT; slot++) if (wanted.equals(PerkCatalog.held(player.getInventory().getStack(slot)))) return slot;
        return -1;
    }

    public void equip(ServerPlayerEntity player, int slot, Perk perk, int level) {
        if (slot < FIRST_SLOT || slot > LAST_SLOT) throw new IllegalArgumentException("Invalid perk slot: " + slot);
        player.getInventory().setStack(slot, perk.item(level));
        update(player);
    }

    public boolean toggle(ServerPlayerEntity player) {
        if (!active.test(player)) return false;
        var hand = player.getMainHandStack();
        var perk = PerkCatalog.held(hand);
        if (perk == null) return false;
        if (!List.of("speed", "ashes_bullet", "absorptionconversion").contains(perk.id())) return false;
        if (switchCooldown.getOrDefault(player.getUuid(), 0) > 0) return true;
        switchCooldown.put(player.getUuid(), 20);
        switch (perk.id()) {
            case "speed" -> {
                int level = hand.getCount() % 3 + 1;
                hand.setCount(level);
                String key = "zb.item.perk.speed.lore0" + (level > 1 ? "." + level : "");
                PerkCatalog.replaceLore(hand, 0, Text.translatable(key));
                player.removeStatusEffect(StatusEffects.SPEED);
                player.sendMessage(Text.translatable("zb.item.perk.speed.tellraw.0", Text.literal(Integer.toString(level)).formatted(Formatting.YELLOW)), false);
            }
            case "ashes_bullet" -> {
                int mode = switch (hand.getCount()) {
                    case 80 -> 60;
                    case 60 -> 40;
                    case 40 -> 20;
                    case 20 -> 1;
                    default -> 80;
                };
                hand.setCount(mode);
                Text detail = mode == 1 ? Text.translatable("zb.item.perk.ashes_bullet.lore3")
                        : Text.translatable("zb.item.perk.ashes_bullet.lore4", Text.literal("§e" + mode + "%"));
                PerkCatalog.replaceLore(hand, 3, detail);
                player.sendMessage(Text.translatable("zb.item.perk.ashes_bullet.tellraw0",
                        Text.translatable("zb.item.perk.ashes_bullet.1"), detail), false);
            }
            case "absorptionconversion" -> {
                boolean defense = !PerkCatalog.mode(hand);
                PerkCatalog.mode(hand, defense);
                PerkCatalog.tint(hand, defense ? 0xffff00 : 0xff0000);
                PerkCatalog.replaceLore(hand, 0, Text.translatable("zb.item.perk.absorptionconversion.lore" + (defense ? "1" : "0")));
                player.sendMessage(Text.translatable("zb.item.perk.absorptionconversion.tellraw0", Text.translatable("zb.item.perk.absorptionconversion.1"),
                        Text.translatable("zb.item.perk.absorptionconversion.tellraw" + (defense ? "2" : "1"))), false);
            }
            default -> throw new IllegalStateException(perk.id());
        }
        player.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1, 1);
        player.getInventory().markDirty();
        update(player);
        return true;
    }

    public void refresh(ServerPlayerEntity player) { update(player); }

    public void tick(List<ServerPlayerEntity> players) {
        for (var player : players) if (active.test(player)) update(player);
        switchCooldown.replaceAll((id, ticks) -> ticks - 1);
        switchCooldown.values().removeIf(ticks -> ticks <= 0);
    }

    public static void syncHealthLimit(ServerPlayerEntity player) {
        modify(player, EntityAttributes.MAX_HEALTH, HEALTH, PlayerPerks.level(player, "extra_health") * 4);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void update(ServerPlayerEntity player) {
        syncHealthLimit(player);
        modify(player, EntityAttributes.KNOCKBACK_RESISTANCE, STABILITY, PlayerPerks.has(player, "no_knockback") ? 1 : 0);
        var speed = item(player, "speed");
        if (!speed.isEmpty()) player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20,
                Math.clamp(speed.getCount() - 1, 0, 2), false, false, false));
    }

    public void clearItems(ServerPlayerEntity player) {
        var inventory = player.getInventory();
        boolean speed = carries(player, "speed");
        for (int slot = 0; slot < PlayerInventory.MAIN_SIZE; slot++) {
            if (PerkCatalog.held(inventory.getStack(slot)) != null) inventory.setStack(slot, ItemStack.EMPTY);
        }
        for (int slot = FIRST_SLOT; slot <= LAST_SLOT; slot++) inventory.setStack(slot, zb.pl.equipment.LoadoutModule.perkSlot(slot));
        if (speed) player.removeStatusEffect(StatusEffects.SPEED);
        clear(player);
    }

    public void clear(ServerPlayerEntity player) {
        switchCooldown.remove(player.getUuid());
        modify(player, EntityAttributes.MAX_HEALTH, HEALTH, 0);
        modify(player, EntityAttributes.KNOCKBACK_RESISTANCE, STABILITY, 0);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void modify(ServerPlayerEntity player, RegistryEntry<EntityAttribute> attribute, Identifier id, int value) {
        var instance = player.getAttributeInstance(attribute);
        if (instance == null) return;
        var previous = instance.getModifier(id);
        if (previous != null && previous.value() == value) return;
        if (previous != null) instance.removeModifier(id);
        if (value > 0) instance.addTemporaryModifier(new EntityAttributeModifier(id, value, EntityAttributeModifier.Operation.ADD_VALUE));
    }
}
