package zb.pl.mob;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Old health in tenths, movement in hundredths and the percentage combat values. */
enum MobSpec {
    ZOMBIE_0("normal_zombie/0", Kind.NORMAL, 440, 1, 23, 150, 0),
    ZOMBIE_1("normal_zombie/1", Kind.NORMAL, 460, 2, 24, 150, 0),
    ZOMBIE_2("normal_zombie/2", Kind.NORMAL, 480, 3, 25, 150, 0),
    ZOMBIE_3("normal_zombie/3", Kind.NORMAL, 500, 4, 26, 150, 0),
    ZOMBIE_4("normal_zombie/4", Kind.NORMAL, 520, 5, 27, 150, 0),
    ZOMBIE_5("normal_zombie/5", Kind.NORMAL, 540, 6, 28, 150, 0),
    ZOMBIE_6("normal_zombie/6", Kind.NORMAL, 580, 7, 29, 150, 0),
    ZOMBIE_7("normal_zombie/7", Kind.NORMAL, 600, 7, 30, 150, 0),
    RESEARCHER_0("electric/researcher/0", Kind.RESEARCHER, 400, 3, 27, 200, 75),
    RESEARCHER_1("electric/researcher/1", Kind.RESEARCHER, 500, 3, 28, 200, 75),
    RESEARCHER_2("electric/researcher/2", Kind.RESEARCHER, 600, 5, 29, 200, 75),
    RESEARCHER_3("electric/researcher/3", Kind.RESEARCHER, 700, 5, 29, 200, 75),
    RESEARCHER_4("electric/researcher/4", Kind.RESEARCHER, 800, 5, 31, 200, 75),
    AUTOMATION_0("electric/automation/0", Kind.AUTOMATION, 300, 2, 15, 140, 50),
    AUTOMATION_1("electric/automation/1", Kind.AUTOMATION, 400, 3, 16, 135, 55),
    AUTOMATION_2("electric/automation/2", Kind.AUTOMATION, 500, 4, 17, 130, 60),
    AUTOMATION_3("electric/automation/3", Kind.AUTOMATION, 600, 5, 18, 125, 65),
    AUTOMATION_4("electric/automation/4", Kind.AUTOMATION, 700, 6, 19, 120, 70),
    AUTOMATION_5("electric/automation/5", Kind.AUTOMATION, 800, 7, 20, 115, 75),
    AUTOMATION_6("electric/automation/6", Kind.AUTOMATION, 900, 8, 21, 110, 80),
    EMPOWERED_0("chaos/empowered/0", Kind.EMPOWERED, 250, 3, 24, 150, 0),
    EMPOWERED_1("chaos/empowered/1", Kind.EMPOWERED, 280, 4, 25, 150, 0),
    SUPER_EMPOWERED_0("chaos/super_empowered/0", Kind.SUPER_EMPOWERED, 280, 4, 25, 150, 0),
    SUPER_EMPOWERED_1("chaos/super_empowered/1", Kind.SUPER_EMPOWERED, 300, 4, 26, 150, 0),
    SUPER_EMPOWERED_2("chaos/super_empowered/2", Kind.SUPER_EMPOWERED, 320, 5, 27, 150, 0),
    SUPER_EMPOWERED_3("chaos/super_empowered/3", Kind.SUPER_EMPOWERED, 340, 5, 28, 150, 0),
    CHAOS_0("chaos/zombie/0", Kind.CHAOS, 340, 5, 28, 150, 0),
    CHAOS_1("chaos/zombie/1", Kind.CHAOS, 360, 5, 29, 150, 0),
    CHAOS_2("chaos/zombie/2", Kind.CHAOS, 380, 5, 30, 150, 0),
    CHAOS_3("chaos/zombie/3", Kind.CHAOS, 400, 5, 31, 150, 0),
    THROW_0("electric/tnt/throw/0", Kind.TNT_THROW, 400, 0.1, 30, 150, -400),
    THROW_1("electric/tnt/throw/1", Kind.TNT_THROW, 440, 0.1, 32, 150, -400),
    THROW_2("electric/tnt/throw/2", Kind.TNT_THROW, 480, 0.1, 34, 150, -400),
    BURST_0("electric/tnt/burst/0", Kind.TNT_BURST, 420, 2, 26, 150, 200),
    BURST_1("electric/tnt/burst/1", Kind.TNT_BURST, 460, 2, 28, 150, 200),
    BURST_2("electric/tnt/burst/2", Kind.TNT_BURST, 500, 2, 30, 150, 200),
    OBVIATE_0("electric/aircraft/obviate/0", Kind.OBVIATE, 500, 0, 20, 100, 0),
    OBVIATE_1("electric/aircraft/obviate/1", Kind.OBVIATE, 800, 0, 20, 100, 0),
    OBVIATE_2("electric/aircraft/obviate/2", Kind.OBVIATE, 1100, 3, 20, 100, 0),
    DISPERSE_0("electric/aircraft/disperse/0", Kind.DISPERSE, 1500, 0, 20, 100, 50),
    DISPERSE_1("electric/aircraft/disperse/1", Kind.DISPERSE, 1800, 0, 20, 100, 50),
    DISPERSE_2("electric/aircraft/disperse/2", Kind.DISPERSE, 2100, 0, 20, 100, 50),
    GIANT("giant/0spawn", Kind.GIANT, 3000, 15, 35, 150, 100),
    GIANT_1("giant/1spawn", Kind.GIANT, 4500, 15, 36, 150, 100),
    GIANT_2("giant/2spawn", Kind.GIANT, 7500, 15, 37, 150, 100),
    GIANT_3("giant/3spawn", Kind.GIANT, 10000, 15, 38, 150, 100),
    BIONIC_0("machine/bionicszombie/0", Kind.BIONIC, 2500, 8, 32, 150, 0),
    BIONIC_1("machine/bionicszombie/1", Kind.BIONIC, 2900, 10, 33, 150, 0),
    BIONIC_2("machine/bionicszombie/2", Kind.BIONIC, 3300, 12, 34, 150, 0),
    BIONIC_3("machine/bionicszombie/3", Kind.BIONIC, 3700, 14, 35, 150, 0),
    WORM_DELTA("worm/delta/0", Kind.WORM, 2000, 5, 25, 150, 0),
    WORM_GAMMA("worm/gamma/0", Kind.WORM, 1000, 3, 25, 150, 0),
    SAMPLE_0("creation/sample/0", Kind.CREATION, 2000, 8, 32, 150, 0),
    SAMPLE_1("creation/sample/1", Kind.CREATION, 2500, 10, 32, 150, 0),
    ELUDE_0("creation/elude/0", Kind.CREATION, 2400, 7, 30, 150, 0),
    ELUDE_1("creation/elude/1", Kind.CREATION, 300, 9, 30, 150, 0),
    RAMPART_0("creation/rampart/0", Kind.CREATION, 4000, 4, 27, 150, 0),
    RAMPART_1("creation/rampart/1", Kind.CREATION, 5000, 6, 28, 150, 0),
    COLLAPSE_0("creation/collapse/0", Kind.CREATION, 2000, 0, 0, 150, 100),
    COLLAPSE_1("creation/collapse/1", Kind.CREATION, 2500, 0, 0, 150, 100),
    DESTRUCTION("creation/destruction/0", Kind.CREATION, 1400, 3, 32, 150, 0),
    DEFEND_0("creation/defend/0", Kind.CREATION, 1600, 5, 28, 150, 0),
    DEFEND_1("creation/defend/1", Kind.CREATION, 2000, 8, 29, 150, 0),
    GIANT_DIAMOND("giant/diamond/0spawn", Kind.GIANT, 22000, 15, 35, 150, 100),
    GIANT_LASER("giant/lasr/0spawn", Kind.GIANT, 16000, 15, 35, 150, 100),
    CREEPER_0("creeper/creeper/0", Kind.CREEPER, 2000, 0, 30, 150, 0),
    CREEPER_1("creeper/creeper/1", Kind.CREEPER, 3000, 0, 30, 150, 0),
    CREEPER_3("creeper/creeper/3", Kind.CREEPER, 5000, 0, 32, 150, 0),
    LIGHTNING_CREEPER_0("creeper/lightningcreeper/0", Kind.CREEPER, 3000, 0, 30, 150, 0),
    LIGHTNING_CREEPER_1("creeper/lightningcreeper/1", Kind.CREEPER, 4000, 0, 30, 150, 0),
    LIGHTNING_CREEPER_3("creeper/lightningcreeper/3", Kind.CREEPER, 6000, 0, 32, 150, 0),
    NUCLEAR_CREEPER_0("creeper/nuclearcreeper/0", Kind.NUCLEAR_CREEPER, 30000, 0, 0, 150, 100),
    NUCLEAR_CREEPER_1("creeper/nuclearcreeper/1", Kind.NUCLEAR_CREEPER, 40000, 0, 0, 150, 100),
    NUCLEAR_CREEPER_2("creeper/nuclearcreeper/2", Kind.NUCLEAR_CREEPER, 50000, 0, 0, 150, 100),
    TERMINAL_0("machine/terminal/0", Kind.TERMINAL, 8000, 17, 34, 150, 100),
    TERMINAL_1("machine/terminal/1", Kind.TERMINAL, 12000, 17, 34, 150, 100),
    WORM_BETA("worm/beta/0", Kind.WORM, 4000, 7, 25, 150, 0),
    WORM_ALPHA("worm/alpha/0", Kind.WORM, 16000, 9, 25, 150, 0),
    RAINBOW_RIFLE("rainbow/rifle/0", Kind.RAINBOW, 2500, 0, 30, 150, 0),
    RAINBOW_SHOTGUN("rainbow/shotgun/0", Kind.RAINBOW, 2500, 0, 30, 150, 0),
    RAINBOW_SNIPER("rainbow/sniper/0", Kind.RAINBOW, 2500, 0, 30, 150, 0),
    RAINBOW_ROCKET("rainbow/rocketlauncher/0", Kind.RAINBOW, 2500, 0, 30, 150, 0),
    RAINBOW_RGB("rainbow/rgb/0", Kind.RAINBOW, 4000, 10, 33, 150, 50),
    AVERT("creation/avert/0", Kind.CREATION, 3600, 11, 30, 150, 0),
    BENEDICTION("creation/benediction/0", Kind.CREATION, 3000, 8, 29, 150, 0),
    CALAMITY("creation/calamity/0", Kind.CREATION, 3000, 12, 32, 150, 0),
    VIRUS("creation/virus/0", Kind.SUPPORT, 3000, 5, 32, 150, 0),
    RESONANCE("creation/resonance/0", Kind.SUPPORT, 4000, 12, 30, 150, 0),
    ELECTRIFICATION("creation/electrification/0", Kind.SUPPORT, 3000, 12, 32, 150, 0),
    CRADLE("creation/cradle/0", Kind.SUPPORT, 4000, 15, 35, 150, 0),
    QUELL("creation/quell/0", Kind.SUPPORT, 5000, 15, 34, 150, 0),
    FUSION("machine/fusion/0", Kind.SUPPORT, 3000, 10, 30, 200, 50),
    GIANT_RAINBOW("giant/rainbow/0spawn", Kind.GIANT, 28000, 15, 36, 150, 100),
    GIANT_RGB("giant/rgb/0spawn", Kind.GIANT, 36000, 15, 38, 150, 100),
    GIANT_MUTATE("giant/mutate/0spawn", Kind.GIANT, 40000, 15, 35, 150, 100),
    ULTIMATE_CHAOS("chaos/ultimate_chaos_zombie/0spawn", Kind.ULTIMATE_CHAOS, 30000, 4, 25, 150, 100);

    enum Kind { BIONIC, WORM, CREATION, CREEPER, NUCLEAR_CREEPER, TERMINAL, RAINBOW, SUPPORT, NORMAL, RESEARCHER, AUTOMATION, EMPOWERED, SUPER_EMPOWERED, CHAOS, TNT_THROW, TNT_BURST, OBVIATE, DISPERSE, GIANT, ULTIMATE_CHAOS }
    private static final Map<String, MobSpec> BY_ID = Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(s -> s.id, Function.identity()));
    final String id;
    final Kind kind;
    final double attack;
    final int health, speed, critical, knockResistance;

    MobSpec(String id, Kind kind, int health, double attack, int speed, int critical, int knockResistance) {
        this.id = id;
        this.kind = kind;
        this.health = health;
        this.attack = attack;
        this.speed = speed;
        this.critical = critical;
        this.knockResistance = knockResistance;
    }

    int variant() { return id.charAt(id.length() - 1) - '0'; }

    MobSpec wormChild() {
        return switch (this) {
            case WORM_ALPHA -> WORM_BETA;
            case WORM_BETA -> WORM_GAMMA;
            case WORM_GAMMA -> WORM_DELTA;
            default -> null;
        };
    }

    static MobSpec forId(String id) { return BY_ID.get(id); }
}
