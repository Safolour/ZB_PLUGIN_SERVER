package zb.pl.perk;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** Vending machine catalog and held items derived from the original slot and lore definitions. */
public final class PerkCatalog {
    private static final String MARKER = "zb.pl.perk";
    private static final String LEVEL = "zb.pl.perk_level";
    private static final String PASSIVE = "zb.pl.perk_mode";
    private static final Data DATA = load();
    private static final Map<String, Perk> BY_ID = DATA.perks.stream()
            .collect(Collectors.toUnmodifiableMap(Perk::id, Function.identity()));

    public record Perk(String id, List<Integer> prices, String menuItem, String heldItem, String model, Integer tint,
                       Integer maxStack, String menuSkin, String heldSkin, String menuName, String heldName,
                       List<JsonElement> menuLore, List<JsonElement> heldLore) {
        public int price(int level) { return level >= prices.size() ? 0 : prices.get(level); }
        public Text name() { return Text.translatable(menuName); }

        private String heldSuffix(int level) {
            return id.equals("extra_health") && level > 1 ? Integer.toString(level - 1) : "";
        }

        public ItemStack item(int level) {
            var item = Registries.ITEM.get(Identifier.of(heldItem)).getDefaultStack();
            item.set(DataComponentTypes.ITEM_MODEL, Identifier.of(model));
            var suffix = heldSuffix(level);
            String title = suffix.isEmpty() ? heldName : "zb.item.perk." + id + suffix + ".1";
            item.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(title));
            if (tint != null) PerkCatalog.tint(item, tint);
            applySkin(item, heldSkin);
            if (maxStack != null) {
                item.remove(DataComponentTypes.MAX_DAMAGE);
                item.set(DataComponentTypes.MAX_STACK_SIZE, maxStack);
            }
            var content = new NbtCompound();
            content.putString(MARKER, id);
            content.putInt(LEVEL, level);
            item.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(content));
            var lore = new ArrayList<>(heldLore.stream().map(PerkCatalog::line).toList());
            if (!suffix.isEmpty()) lore.set(0, Text.translatable("zb.item.perk." + id + suffix + ".lore0"));
            item.set(DataComponentTypes.LORE, new LoreComponent(lore));
            return item;
        }

        public ItemStack offer(int level, int gold) {
            var item = Registries.ITEM.get(Identifier.of(menuItem)).getDefaultStack();
            applySkin(item, menuSkin);
            int charge = price(level);
            Formatting color = charge == 0 ? Formatting.GREEN : gold < charge ? Formatting.RED : Formatting.YELLOW;
            String title = id.equals("extra_health") && level > 0 ? menuName + level : menuName;
            item.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(title).formatted(color).styled(style -> style.withItalic(false)));
            var lore = new ArrayList<>(menuLore.stream().map(PerkCatalog::line).toList());
            if (id.equals("extra_health") && level > 0) {
                lore.set(0, Text.translatable(title + ".lore0").formatted(Formatting.RED).styled(style -> style.withItalic(false)));
            }
            if (charge > 0) {
                String coins = "§6" + String.format(java.util.Locale.US, "%,d", charge) + "§r";
                lore.set(lore.size() - 3, Text.translatable("zb.shop.item.lore0", Text.literal(coins)));
                lore.set(lore.size() - 1, Text.translatable("zb.shop.item.lore" + (gold >= charge ? 3 : 2)));
            } else {
                lore.removeLast();
                lore.removeLast();
            }
            item.set(DataComponentTypes.LORE, new LoreComponent(lore));
            return item;
        }

        /** The old replacement page retains each equipped icon and overlays the new perk's offer. */
        public ItemStack replacementOffer(ItemStack equipped, int gold) {
            var previous = Objects.requireNonNull(held(equipped));
            var item = equipped.copy();
            item.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(menuName).formatted(Formatting.BLUE)
                    .styled(style -> style.withItalic(false)));
            var lore = new ArrayList<>(offer(0, gold).get(DataComponentTypes.LORE).lines());
            String previousLevel = previous.id.equals("extra_health") ? Integer.toString(level(equipped)) : "";
            lore.add(lore.size() - 3, Text.translatable("zb.shop.item.lore4",
                    Text.translatable("zb.shop.tellraw." + previous.id + previousLevel + ".0")));
            lore.set(lore.size() - 1, Text.translatable("zb.shop.item.lore5"));
            item.set(DataComponentTypes.LORE, new LoreComponent(lore));
            return item;
        }

        public Text purchaseMessage(int level) {
            var label = Text.translatable("zb.shop.tellraw." + id + heldSuffix(level) + ".1");
            return id.equals("extra_health")
                    ? Text.translatable("zb.shop.tellraw.11", label, Text.literal(Integer.toString(level)).formatted(Formatting.GREEN))
                    : Text.translatable("zb.shop.tellraw.9", label);
        }
    }

    public record Decoration(double x, double y, double z, String skin) { }
    private record Data(List<Perk> perks, List<Map<Integer, String>> layouts, List<Decoration> decoration) { }
    private PerkCatalog() { }

    public static List<Decoration> decoration() { return DATA.decoration; }
    public static List<Perk> all() { return DATA.perks; }

    public static Perk named(String id) { return id == null ? null : BY_ID.get(id); }

    public static Map<Integer, String> sheet(int round) {
        return DATA.layouts.get(round >= 41 ? 4 : round >= 36 ? 3 : round >= 31 ? 2 : round >= 21 ? 1 : 0);
    }

    public static Perk held(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data == null ? null : named(data.copyNbt().getString(MARKER, ""));
    }

    public static int level(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data == null ? 0 : data.copyNbt().getInt(LEVEL, 0);
    }

    static boolean mode(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getBoolean(PASSIVE, false);
    }

    static void mode(ItemStack stack, boolean enabled) {
        var data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        data.putBoolean(PASSIVE, enabled);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
    }

    static void tint(ItemStack item, int color) {
        item.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.empty(), Optional.of(color), List.of(), Optional.empty()));
        item.set(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.POTION_CONTENTS, true));
    }

    static void replaceLore(ItemStack stack, int row, Text text) {
        var lore = new ArrayList<>(stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT).lines());
        if (row < lore.size()) lore.set(row, text);
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
    }

    private static void applySkin(ItemStack stack, String skin) {
        if (skin == null) return;
        var properties = new PropertyMap();
        properties.put("textures", new Property("textures", skin));
        stack.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
    }

    private static Text line(JsonElement caption) {
        return TextCodecs.CODEC.parse(JsonOps.INSTANCE, caption).getOrThrow();
    }

    private static Data load() {
        try (var stream = Objects.requireNonNull(PerkCatalog.class.getResourceAsStream("/zb_pl/perks.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Data.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read PL perks", e);
        }
    }
}
