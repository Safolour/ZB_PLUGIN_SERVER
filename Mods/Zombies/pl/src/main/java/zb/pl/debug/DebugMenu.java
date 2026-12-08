package zb.pl.debug;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.ClickEvent;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Reproduces the original clickable debug chat menu row-by-row. */
public final class DebugMenu {
    private static final String PREFIX = "zb.debug.menu.tellraw.";
    private static final List<String> LEVELS = List.of("i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x");
    private record Choice(String key, String command) { }

    private DebugMenu() { }

    public static void show(ServerPlayerEntity player, String page) {
        lines(page).forEach(line -> player.sendMessage(line, false));
    }

    static List<Text> lines(String page) {
        List<Text> lines = new ArrayList<>();
        switch (page) {
            case "" -> root(lines);
            case "items" -> items(lines);
            case "guns" -> guns(lines);
            case "melee" -> melee(lines);
            case "skills" -> skills(lines);
            case "perks" -> perks(lines);
            case "powers" -> powers(lines);
            default -> throw new IllegalArgumentException("Unknown debug menu page: " + page);
        }
        return List.copyOf(lines);
    }

    private static void root(List<Text> lines) {
        header(lines);
        row(lines,
                choice("zb.debug.menu.tellraw.round_freeze", "/menu freeze"),
                choice("zb.debug.menu.tellraw.round_restart", "/menu restart"));
        row(lines,
                choice("zb.debug.menu.tellraw.mob_kill", "/menu clear"),
                choice("zb.debug.menu.tellraw.get_item", "/menu items"),
                choice("zb.debug.menu.tellraw.ammo", "/menu ammo"));
        footer(lines);
    }

    private static void items(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.melee", "/menu melee"));
        row(lines, choice("zb.debug.menu.tellraw.gun", "/menu guns"));
        row(lines, choice("zb.debug.menu.tellraw.skill", "/menu skills"));
        row(lines, choice("zb.debug.menu.tellraw.perk", "/menu perks"));
        row(lines, choice("zb.debug.menu.tellraw.powerup", "/menu powers"));
        row(lines, choice("zb.debug.menu.tellraw.gold", "/menu gold"));
        row(lines, choice("zb.debug.menu.tellraw.reset", "/menu reset"));
        footer(lines);
    }

    private static void melee(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.clear", "/menu clearhand"));
        row(lines,
                choice("zb.debug.menu.tellraw.knife", "/menu knife"),
                choice("zb.debug.menu.tellraw.i", "/menu knife ultimate"));
        row(lines,
                choice("zb.debug.menu.tellraw.puncher", "/menu puncher"),
                choice("zb.debug.menu.tellraw.i", "/menu puncher ultimate"));
        footer(lines);
    }

    private static void guns(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.clear", "/menu clearhand"));
        weapon(lines, "pistol", "pistol", "ultimatepistol");
        weapon(lines, "practicegun", "practicegun", "ultimatepracticegun");
        weapon(lines, "rifle", "rifle", "ultimaterifle");
        weapon(lines, "sniper", "sniper", "ultimatesniper");
        weapon(lines, "shotgun", "shotgun", "ultimateshotgun");
        weapon(lines, "doubleshotgun", "doubleshotgun", "ultimatedoubleshotgun", "ultimatedoubleshotgunii", "ultimatedoubleshotguniii");
        weapon(lines, "magnum", "magnum", "ultimatemagnum");
        weapon(lines, "machinegun", "machinegun", "ultimatemachinegun");
        weapon(lines, "rocketlauncher", "rocketlauncher", "ultimaterocketlauncher");
        weapon(lines, "golddigger", "golddigger", "ultimategolddigger", "ultimategolddiggerii",
                "ultimategolddiggeriii", "ultimategolddiggeriv", "ultimategolddiggerv");
        weapon(lines, "soaker", "soaker", "ultimatesoaker");
        weapon(lines, "airgun", "airgun", "ultimateairgun");
        weapon(lines, "eldergun", "eldergun", "ultimateeldergun");
        weapon(lines, "musicgun", "musicgun", "ultimatemusicgun");
        weapon(lines, "snowballcannon", "snowballcannon", "ultimatesnowballcannon");
        weapon(lines, "zapper", "zapper", "ultimatezapper");
        weapon(lines, "flamethrower", "flamethrower", "ultimateflamethrower");
        weapon(lines, "ashesflamethrower", "ashesflamethrower", "ultimateashesflamethrower");
        weapon(lines, "soulflamethrower", "soulflamethrower", "ultimatesoulflamethrower");
        weapon(lines, "aurora", "aurora", "ultimateaurora");
        weapon(lines, "lament", "lament", "ultimatelament");
        row(lines, heading("coppergun"), gun("coppergun_default", "coppergun"),
                gun("coppergun_exposed", "exposedcoppergun"), gun("coppergun_weathered", "weatheredcoppergun"),
                gun("coppergun_oxidized", "oxidizedcoppergun"));
        weapon(lines, "resonance", "resonance");
        weapon(lines, "parallax", "parallax");
        weapon(lines, "rainbowrifle", "rainbowrifle", "ultimaterainbowrifle", "ultimaterainbowrifleii", "ultimaterainbowrifleiii");
        weapon(lines, "rainbowsniper", "rainbowsniper", "ultimaterainbowsniper", "ultimaterainbowsniperii", "ultimaterainbowsniperiii");
        weapon(lines, "rainbowshotgun", "rainbowshotgun", "ultimaterainbowshotgun", "ultimaterainbowshotgunii", "ultimaterainbowshotguniii");
        weapon(lines, "rainbowrocketlauncher", "rainbowrocketlauncher", "ultimaterainbowrocketlauncher",
                "ultimaterainbowrocketlauncherii", "ultimaterainbowrocketlauncheriii");
        weapon(lines, "season_spring", "season_spring", "ultimateseason_spring");
        weapon(lines, "season_summer", "season_summer", "ultimateseason_summer");
        weapon(lines, "season_autumn", "season_autumn", "ultimateseason_autumn");
        weapon(lines, "season_winter", "season_winter", "ultimateseason_winter");
        weapon(lines, "blueprint", "blueprint");
        functionThresholds(lines);
        weapon(lines, "paradox", "paradox");
        footer(lines);
    }

    private static void weapon(List<Text> lines, String label, String... ids) {
        Choice[] choices = new Choice[ids.length];
        for (int index = 0; index < ids.length; index++) {
            choices[index] = gun(index == 0 ? label : LEVELS.get(index - 1), ids[index]);
        }
        row(lines, choices);
    }

    private static void functionThresholds(List<Text> lines) {
        MutableText line = Text.empty().append(label("function"));
        for (int threshold = 1000; threshold >= 200; threshold -= 100) {
            Formatting color = threshold >= 800 ? Formatting.WHITE : threshold >= 600 ? Formatting.YELLOW : Formatting.RED;
            line.append(" ");
            MutableText label = Text.literal("[" + threshold + "]").formatted(color, Formatting.BOLD);
            line.append(link(label, "/menu function " + threshold));
        }
        lines.add(line);
    }

    private static void skills(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.clear", "/menu clearhand"));
        row(lines, choice("zb.debug.menu.tellraw.lightningrod", "/menu skill lightningrod"));
        row(lines, choice("zb.debug.menu.tellraw.heal", "/menu skill heal"));
        row(lines, choice("zb.debug.menu.tellraw.gyrokineticwand", "/menu skill gyrokineticwand"));
        row(lines, choice("zb.debug.menu.tellraw.echo", "/menu skill echo"));
        footer(lines);
    }

    private static void perks(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.clear", "/menu clearperks"), choice("zb.debug.menu.tellraw.back", "/menu items"));
        Choice[] health = new Choice[11];
        health[0] = heading("extra_health");
        for (int index = 0; index < LEVELS.size(); index++) {
            health[index + 1] = choice(PREFIX + LEVELS.get(index), "/menu perk extra_health " + (index + 1));
        }
        row(lines, health);
        row(lines, choice("zb.debug.menu.tellraw.fast_revive", "/menu perk fast_revive"),
                choice("zb.debug.menu.tellraw.quick_fire", "/menu perk quick_fire"),
                choice("zb.debug.menu.tellraw.speed", "/menu perk speed"),
                choice("zb.debug.menu.tellraw.frozen_bullet", "/menu perk frozen_bullet"));
        row(lines, choice("zb.debug.menu.tellraw.gold_thrower", "/menu perk gold_thrower"),
                choice("zb.debug.menu.tellraw.double_bullet", "/menu perk double_bullet"),
                choice("zb.debug.menu.tellraw.fast_regeneration", "/menu perk fast_regeneration"),
                choice("zb.debug.menu.tellraw.gravity_bullet", "/menu perk gravity_bullet"));
        row(lines, choice("zb.debug.menu.tellraw.flame_bullet", "/menu perk flame_bullet"),
                choice("zb.debug.menu.tellraw.ashes_bullet", "/menu perk ashes_bullet"),
                choice("zb.debug.menu.tellraw.neutralization_bullet", "/menu perk neutralization_bullet"),
                choice("zb.debug.menu.tellraw.lightning_bullet", "/menu perk lightning_bullet"));
        row(lines, choice("zb.debug.menu.tellraw.selfexplosion", "/menu perk selfexplosion"),
                choice("zb.debug.menu.tellraw.no_knockback", "/menu perk no_knockback"),
                choice("zb.debug.menu.tellraw.absorptionconversion", "/menu perk absorptionconversion"),
                choice("zb.debug.menu.tellraw.magnetic_bullet", "/menu perk magnetic_bullet"));
        footer(lines);
    }

    private static void powers(List<Text> lines) {
        header(lines);
        row(lines, choice("zb.debug.menu.tellraw.back", "/menu items"));
        row(lines, power("maxammo"), power("instakill"), power("doublegold"), power("triplegold"), power("quadruplegold"));
        row(lines, power("bonusgold"), power("shoppingspree"), power("carpenter"), power("purification"));
        footer(lines);
    }

    private static Choice power(String id) { return choice("zb.powerup." + id + ".3", "/menu power " + id); }

    private static void header(List<Text> lines) {
        lines.add(Text.literal("\n\n\n"));
        lines.add(label("0"));
        lines.add(label("1"));
    }

    private static void footer(List<Text> lines) { lines.add(label("2")); }

    private static Text label(String key) { return Text.translatable(PREFIX + key); }
    private static Choice heading(String key) { return choice(PREFIX + key, null); }
    private static Choice gun(String key, String id) { return choice(PREFIX + key, "/menu gun " + id); }
    private static Choice choice(String key, String command) { return new Choice(key, command); }

    private static void row(List<Text> lines, Choice... choices) {
        MutableText line = Text.empty();
        for (int index = 0; index < choices.length; index++) {
            if (index > 0) line.append(" ");
            Choice choice = choices[index];
            MutableText label = Text.translatable(choice.key());
            line.append(choice.command() == null ? label : link(label, choice.command()));
        }
        lines.add(line);
    }

    private static MutableText link(Text text, String command) {
        return text.copy().styled(style -> style.withClickEvent(new ClickEvent.RunCommand(command)));
    }
}
