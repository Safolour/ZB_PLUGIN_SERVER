package zb.pl.weapon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import zb.pl.equipment.EquipmentItems;

/** Shared firearm data. Damage uses tenths and the source range uses half-block steps. */
public enum Gun implements CombatStrike {
    PRACTICE("practicegun"), ULTIMATE_PRACTICE("ultimatepracticegun"),
    SNIPER("sniper"), ULTIMATE_SNIPER("ultimatesniper"),
    ROCKET_LAUNCHER("rocketlauncher"), ULTIMATE_ROCKET_LAUNCHER("ultimaterocketlauncher"),
    ELDER_GUN("eldergun"), ULTIMATE_ELDER_GUN("ultimateeldergun"),
    PISTOL("pistol"),
    RIFLE("rifle"),
    SHOTGUN("shotgun"),
    MAGNUM("magnum"),
    MACHINEGUN("machinegun"),
    SOUL_FLAMETHROWER("soulflamethrower"),
    ULTIMATE_PISTOL("ultimatepistol"),
    ULTIMATE_RIFLE("ultimaterifle"),
    ULTIMATE_SHOTGUN("ultimateshotgun"),
    ULTIMATE_MAGNUM("ultimatemagnum"),
    ULTIMATE_MACHINEGUN("ultimatemachinegun"),
    ULTIMATE_SOUL_FLAMETHROWER("ultimatesoulflamethrower"),
    ZAPPER("zapper"), ULTIMATE_ZAPPER("ultimatezapper"),
    RAINBOW_RIFLE("rainbowrifle"), ULTIMATE_RAINBOW_RIFLE("ultimaterainbowrifle"),
    ULTIMATE_RAINBOW_RIFLE_II("ultimaterainbowrifleii"), ULTIMATE_RAINBOW_RIFLE_III("ultimaterainbowrifleiii"),
    GOLD_DIGGER("golddigger"), ULTIMATE_GOLD_DIGGER("ultimategolddigger"), ULTIMATE_GOLD_DIGGER_II("ultimategolddiggerii"),
    ULTIMATE_GOLD_DIGGER_III("ultimategolddiggeriii"), ULTIMATE_GOLD_DIGGER_IV("ultimategolddiggeriv"), ULTIMATE_GOLD_DIGGER_V("ultimategolddiggerv"),
    DOUBLE_SHOTGUN("doubleshotgun"), ULTIMATE_DOUBLE_SHOTGUN("ultimatedoubleshotgun"),
    ULTIMATE_DOUBLE_SHOTGUN_II("ultimatedoubleshotgunii"), ULTIMATE_DOUBLE_SHOTGUN_III("ultimatedoubleshotguniii"),
    SOAKER("soaker"), ULTIMATE_SOAKER("ultimatesoaker"),
    FLAMETHROWER("flamethrower"), ULTIMATE_FLAMETHROWER("ultimateflamethrower"),
    AIR_GUN("airgun"), ULTIMATE_AIR_GUN("ultimateairgun"),
    MUSIC_GUN("musicgun"), ULTIMATE_MUSIC_GUN("ultimatemusicgun"),
    RAINBOW_SHOTGUN("rainbowshotgun"), ULTIMATE_RAINBOW_SHOTGUN("ultimaterainbowshotgun"),
    ULTIMATE_RAINBOW_SHOTGUN_II("ultimaterainbowshotgunii"), ULTIMATE_RAINBOW_SHOTGUN_III("ultimaterainbowshotguniii"),
    RAINBOW_SNIPER("rainbowsniper"), ULTIMATE_RAINBOW_SNIPER("ultimaterainbowsniper"),
    ULTIMATE_RAINBOW_SNIPER_II("ultimaterainbowsniperii"), ULTIMATE_RAINBOW_SNIPER_III("ultimaterainbowsniperiii"),
    LAMENT("lament"), ULTIMATE_LAMENT("ultimatelament"),
    SPRING("season_spring"), ULTIMATE_SPRING("ultimateseason_spring"),
    SUMMER("season_summer"), ULTIMATE_SUMMER("ultimateseason_summer"),
    AUTUMN("season_autumn"), ULTIMATE_AUTUMN("ultimateseason_autumn"),
    WINTER("season_winter"), ULTIMATE_WINTER("ultimateseason_winter"),
    COPPER_GUN("coppergun"), EXPOSED_COPPER_GUN("exposedcoppergun"),
    WEATHERED_COPPER_GUN("weatheredcoppergun"), OXIDIZED_COPPER_GUN("oxidizedcoppergun"),
    SNOWBALL_CANNON("snowballcannon"), ULTIMATE_SNOWBALL_CANNON("ultimatesnowballcannon"),
    RAINBOW_ROCKET_LAUNCHER("rainbowrocketlauncher"), ULTIMATE_RAINBOW_ROCKET_LAUNCHER("ultimaterainbowrocketlauncher"),
    ULTIMATE_RAINBOW_ROCKET_LAUNCHER_II("ultimaterainbowrocketlauncherii"), ULTIMATE_RAINBOW_ROCKET_LAUNCHER_III("ultimaterainbowrocketlauncheriii"),
    ASHES_FLAMETHROWER("ashesflamethrower"), ULTIMATE_ASHES_FLAMETHROWER("ultimateashesflamethrower"),
    AURORA("aurora"), ULTIMATE_AURORA("ultimateaurora"), RESONANCE("resonance"), PARALLAX("parallax"),
    BLUEPRINT("blueprint", "diamond_pickaxe", 2, 450, 50, 11, 20, 24, 30, 9, 11),
    FUNCTION("function"), PARADOX("paradox");

    private static final Map<String, Gun> BY_ID = Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(Gun::id, Function.identity()));
    private final AuthoredGun authored;
    private static final String COMPONENT_KEY = "zb.pl.gun";
    private final String id;
    private final Identifier model;
    private final int descriptionLines, ammo, magazine, rate, reload, halfBlockSteps, damageTenths, hitGold, criticalGold;

    Gun(String id, String model, int descriptionLines, int ammo, int magazine, int rate, int reload, int halfBlockSteps,
        int damageTenths, int hitGold, int criticalGold) {
        this(id, model, descriptionLines, ammo, magazine, rate, reload, halfBlockSteps, damageTenths, hitGold, criticalGold, null);
    }

    Gun(String id) { this(AuthoredGun.get(id)); }

    private Gun(AuthoredGun data) {
        this(data.id(), data.model(), data.descriptionLines(), data.ammo(), data.magazine(), data.rate(), data.reload(),
                data.halfBlockSteps(), data.damage(), data.gold(), data.criticalGold(), data);
    }

    private Gun(String id, String model, int descriptionLines, int ammo, int magazine, int rate, int reload, int halfBlockSteps,
                int damageTenths, int hitGold, int criticalGold, AuthoredGun authored) {
        this.authored = authored;
        this.id = id;
        this.model = Identifier.of(model);
        this.descriptionLines = descriptionLines;
        this.ammo = ammo;
        this.magazine = magazine;
        this.rate = rate;
        this.reload = reload;
        this.halfBlockSteps = halfBlockSteps;
        this.damageTenths = damageTenths;
        this.hitGold = hitGold;
        this.criticalGold = criticalGold;
    }

    public static Gun named(String id) { return id == null ? null : BY_ID.get(id); }
    public String id() { return id; }
    public Identifier itemModel() { return model; }
    public boolean isGun() { return true; }
    public Gun sourceGun() { return this; }
    public int damageTenths() { return damageTenths; }
    public int ammo() { return ammo; }
    public int magazine() { return magazine; }
    public int shotIntervalTicks() { return rate; }
    public int reloadTicks() { return reload; }
    public int range() { return halfBlockSteps / 2; }
    public int halfBlockRange() { return halfBlockSteps; }
    public int hitGold() { return hitGold; }
    public int criticalGold() { return criticalGold; }

    public Gun family() { return authored == null ? this : named(authored.family()); }

    public Gun upgrade() { return authored == null ? BLUEPRINT : named(authored.upgrade()); }

    private Gun previous() { return authored == null ? null : named(authored.previous()); }

    public boolean maximum() {
        return switch (this) {
            case RESONANCE, PARALLAX, FUNCTION -> true;
            default -> family() == COPPER_GUN || previous() != null && upgrade() == null;
        };
    }
    public int upgradeRank() {
        if (authored == null) return 1;
        return Math.max(1, authored.rank() + (family() == RAINBOW_SHOTGUN || family() == RAINBOW_ROCKET_LAUNCHER ? 1 : 0));
    }
    public AuthoredGun authored() { return authored; }
    public int pierce() { return authored == null ? 0 : authored.pierce(); }

    public int oxidationThreshold() {
        return switch (this) {
            case COPPER_GUN -> 150;
            case EXPOSED_COPPER_GUN -> 110;
            case WEATHERED_COPPER_GUN -> 85;
            default -> 0;
        };
    }

    public Gun oxidize() {
        return switch (this) {
            case COPPER_GUN -> EXPOSED_COPPER_GUN;
            case EXPOSED_COPPER_GUN -> WEATHERED_COPPER_GUN;
            case WEATHERED_COPPER_GUN -> OXIDIZED_COPPER_GUN;
            default -> throw new IllegalStateException("Copper gun reached its final stage");
        };
    }

    public int reflection() { return authored == null ? 0 : authored.reflection(); }
    public int waveTicks() { return authored == null ? 0 : authored.waveTicks(); }
    public int wavePunch() { return authored == null ? 0 : authored.wavePunch(); }
    public int punch() { return authored == null ? 0 : authored.punch(); }

    public int extraRounds() { return authored == null ? 0 : authored.extraRounds(); }

    public int burstDelay() { return authored == null ? 0 : authored.extraDelay() + 1; }

    /** The six purchase lines for this offer. */
    public List<Text> shopStatLines() {
        return shopStatLines(numbers());
    }

    static List<Text> shopStatLines(List<String> numbers) {
        List<Text> lines = new ArrayList<>(numbers.size());
        for (int index = 0; index < numbers.size(); index++) {
            lines.add(Text.translatable("zb.item.gun." + index, Text.literal(numbers.get(index)).formatted(Formatting.GREEN)));
        }
        return lines;
    }

    private List<Text> statLines(boolean compare) {
        var numbers = numbers();
        Gun predecessor = compare ? previous() : null;
        var base = predecessor == null ? numbers : predecessor.numbers();
        List<Text> lines = new ArrayList<>();
        for (int line = 0; line < numbers.size(); line++) {
            String current = numbers.get(line);
            String previous = base.get(line);
            var value = Text.literal(current).formatted(Formatting.GREEN);
            if (!previous.equals(current) && (line != 5 || this == ULTIMATE_SOUL_FLAMETHROWER)) {
                String suffix = (line == 3 || line == 4) && this != ULTIMATE_SOUL_FLAMETHROWER ? "s" : "";
                value = Text.literal(previous + suffix + " ➜ ").formatted(Formatting.DARK_GRAY).append(value);
            }
            lines.add(Text.translatable("zb.item.gun." + line, value));
        }
        if (this == ULTIMATE_PISTOL || authored != null && authored.burstLore()) {
            var number = Text.literal(Integer.toString(extraRounds() + 1)).formatted(Formatting.GREEN);
            if (predecessor != null && predecessor.extraRounds() != extraRounds()) {
                number = Text.literal((predecessor.extraRounds() + 1) + " ➜ ").formatted(Formatting.DARK_GRAY).append(number);
            }
            lines.add(Text.translatable("zb.item.gun.6", number));
        }
        if (family() == SOUL_FLAMETHROWER) {
            lines.add(Text.translatable("zb.item.gun.7", Text.literal("0.5").formatted(Formatting.GREEN)));
            lines.add(Text.translatable("zb.item.gun.12", Text.literal("1-3").formatted(Formatting.GREEN)));
            lines.add(Text.translatable("zb.item.gun.11", Text.literal("7.5").formatted(Formatting.GREEN)));
        }
        return lines;
    }

    private List<String> numbers() {
        String reloadText = switch (this) {
            case SOUL_FLAMETHROWER -> "3.00";
            case ULTIMATE_SOUL_FLAMETHROWER -> "1.80";
            default -> seconds(reload);
        };
        return List.of((damageTenths / 10) + "." + (damageTenths % 10), Integer.toString(ammo),
                Integer.toString(magazine), seconds(rate), reloadText, Integer.toString(range()));
    }

    public ItemStack createItem() {
        String key = "zb.item.gun." + id;
        var item = EquipmentItems.named(Items.CARROT_ON_A_STICK, key + ".name");
        item.set(DataComponentTypes.ITEM_MODEL, model);
        if (this == PARADOX) item.set(DataComponentTypes.TOOLTIP_STYLE, Identifier.ofVanilla(id));
        item.set(DataComponentTypes.MAX_DAMAGE, 10000);
        if (authored != null ? authored.enchantment() : previous() != null) EquipmentItems.enchantedAppearance(item);
        NbtCompound marker = new NbtCompound();
        marker.putString(COMPONENT_KEY, id);
        item.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(marker));
        if (authored != null) {
            var presentation = GunItemText.forGun(id);
            item.set(DataComponentTypes.CUSTOM_NAME, presentation.name().copy());
            item.set(DataComponentTypes.LORE, new LoreComponent(presentation.lore()));
        } else {
            var lore = new ArrayList<Text>();
            for (int line = 0; line < descriptionLines; line++) lore.add(Text.translatable(key + ".lore." + line));
            lore.add(Text.empty());
            lore.addAll(statLines(true));
            lore.add(Text.empty());
            lore.add(Text.translatable("zb.item.gun.end.0"));
            lore.add(Text.translatable("zb.item.gun.end.1"));
            item.set(DataComponentTypes.LORE, new LoreComponent(lore));
        }
        return item;
    }

    public static Gun of(ItemStack item) {
        var data = item.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return null;
        String id = data.copyNbt().getString(COMPONENT_KEY, "");
        return named(id);
    }

    static String seconds(int ticks) {
        return (ticks / 20) + "." + ((ticks % 20) * 5);
    }
}
