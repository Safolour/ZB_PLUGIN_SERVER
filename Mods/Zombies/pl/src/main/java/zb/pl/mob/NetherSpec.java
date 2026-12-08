package zb.pl.mob;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import zb.pl.element.FireElement;

/** Attributes are the authored PL values. Health uses tenths and speed uses hundredths. */
enum NetherSpec {
    FIRE_0("nether/crimson/fire_zombie/0", Kind.FIRE_ZOMBIE, 300, 4, 30, 150, 0),
    SKELETON_0("nether/crimson/fire_skeleton/0", Kind.SKELETON, 250, 0, 20, 200, 0),
    SKELETON_1("nether/crimson/fire_skeleton/1", Kind.SKELETON, 300, 0, 20, 200, 0),
    GUARD_0("nether/crimson/crimson_guardian_zombie/0", Kind.GUARD, 440, 2, 28, 120, 50),
    GUARD_1("nether/crimson/crimson_guardian_zombie/1", Kind.GUARD, 480, 2.5, 30, 120, 50),
    GUARD_2("nether/crimson/crimson_guardian_zombie/2", Kind.GUARD, 520, 3, 32, 120, 50),
    FLAME_0("nether/crimson/flame/0", Kind.FLAME, 200, 3, 25, 50, 200),
    FLAME_1("nether/crimson/flame/1", Kind.FLAME, 200, 3, 25, 50, 200),
    BOMBER_0("remains/bomber/0", Kind.BOMBER, 400, 0.1, 25, 150, -400),
    BOMBER_1("remains/bomber/1", Kind.BOMBER, 440, 0.1, 25, 150, -400),
    BOMBER_2("remains/bomber/2", Kind.BOMBER, 480, 0.1, 26, 150, -400),
    BOMBER_3("remains/bomber/3", Kind.BOMBER, 520, 0.1, 26, 150, -400),
    DROPSHIP("remains/dropship/0", Kind.DROPSHIP, 8000, 0, 0, 100, 100),
    BLAZE_0("remains/blaze/0", Kind.BLAZE, 2000, 0, 0, 200, 100),
    BLAZE_1("remains/blaze/1", Kind.BLAZE, 3000, 0, 0, 200, 100),
    MAGMA_0("remains/magmaslime/0", Kind.MAGMA, 1200, 2, 100, 150, 0),
    MAGMA_1("remains/magmaslime/1", Kind.MAGMA, 1650, 2.5, 100, 150, 0),
    MAGMA_2("remains/magmaslime/2", Kind.MAGMA, 2100, 3, 100, 150, 0),
    MAGMA_BOSS_0("remains/magmaslimeboss/0", Kind.MAGMA_BOSS, 12000, 1, 0, 150, 100),
    MAGMA_BOSS_1("remains/magmaslimeboss/1", Kind.MAGMA_BOSS, 16500, 1, 0, 150, 100),
    SOUL_FIRE_0("nether/warped/soul_fire_zombie/0", Kind.SOUL_FIRE, 400, 5, 31, 150, 0),
    SOUL_FIRE_1("nether/warped/soul_fire_zombie/1", Kind.SOUL_FIRE, 500, 5, 32, 150, 0),
    STRAY_0("nether/warped/warped_skeleton/0", Kind.STRAY, 300, 1, 20, 200, 0),
    STRAY_1("nether/warped/warped_skeleton/1", Kind.STRAY, 350, 1, 20, 200, 0),
    WARPED_GUARD_0("nether/warped/warped_guardian_zombie/0", Kind.WARPED_GUARD, 500, 3, 30, 120, 50),
    WARPED_GUARD_1("nether/warped/warped_guardian_zombie/1", Kind.WARPED_GUARD, 600, 3.5, 32, 120, 50),
    SOUL_FLAME_0("nether/warped/soul_flame/0", Kind.SOUL_FLAME, 300, 4, 25, 50, 200),
    SOUL_FLAME_1("nether/warped/soul_flame/1", Kind.SOUL_FLAME, 400, 5, 25, 50, 200),
    TELEPORTER_0("nether/warped/teleporter/0", Kind.TELEPORTER, 600, 6, 30, 150, 0),
    TELEPORTER_1("nether/warped/teleporter/1", Kind.TELEPORTER, 800, 7, 30, 150, 0),
    MELT_0("nether/ashes/melt_zombie/0", Kind.MELT, 1000, 8, 26, 150, 50),
    MELT_1("nether/ashes/melt_zombie/1", Kind.MELT, 1400, 10, 27, 150, 50),
    ASH_SKELETON_0("nether/ashes/ash_skeleton/0", Kind.ASH_SKELETON, 500, 1, 20, 200, 0),
    ASH_SKELETON_1("nether/ashes/ash_skeleton/1", Kind.ASH_SKELETON, 550, 1, 20, 200, 0),
    ASH_WIZARD_0("nether/ashes/ash_wizard/0", Kind.ASH_WIZARD, 2000, 20, 5, 200, 100),
    ASH_WIZARD_1("nether/ashes/ash_wizard/1", Kind.ASH_WIZARD, 3000, 20, 5, 200, 100),
    SUICIDE("nether/ashes/suicide_zombie/0", Kind.SUICIDE, 800, 3, 25, 150, 0),
    METEOR_0("nether/ashes/meteor/0", Kind.METEOR, 1400, 0, 20, 50, 0),
    METEOR_1("nether/ashes/meteor/1", Kind.METEOR, 2400, 0, 20, 50, 0),
    ASHES("nether/ashes/ashes/0", Kind.ASHES, 400, 6, 25, 50, 200),
    BOMBER_4("remains/bomber/4", Kind.BOMBER, 560, 0.1, 27, 150, -400),
    BOMBER_5("remains/bomber/5", Kind.BOMBER, 600, 0.1, 27, 150, -400),
    BOMBER_6("remains/bomber/6", Kind.BOMBER, 640, 0.1, 28, 150, -400),
    BLAZE_2("remains/blaze/2", Kind.BLAZE, 4000, 0, 0, 200, 100),
    BLAZE_3("remains/blaze/3", Kind.BLAZE, 5000, 0, 0, 200, 100),
    MAGMA_3("remains/magmaslime/3", Kind.MAGMA, 2550, 3.5, 100, 150, 0),
    MAGMA_4("remains/magmaslime/4", Kind.MAGMA, 3000, 4, 100, 150, 0),
    MAGMA_BOSS_2("remains/magmaslimeboss/2", Kind.MAGMA_BOSS, 21000, 1, 0, 150, 100),
    SPIRIT_GHAST_0("nether/spirit/ghast/0", Kind.SPIRIT_GHAST, 2000, 0, 0, 150, 100),
    SPIRIT_GHAST_1("nether/spirit/ghast/1", Kind.SPIRIT_GHAST, 3000, 0, 0, 150, 100),
    FOLLOWER_0("nether/spirit/monhan_follower/0", Kind.FOLLOWER, 2400, 8, 30, 300, 0),
    FOLLOWER_1("nether/spirit/monhan_follower/1", Kind.FOLLOWER, 3600, 11, 33, 300, 0),
    ANNIHILATE("nether/spirit/annihilate/0", Kind.ANNIHILATE, 2000, 15, 10, 150, 100),
    SPIRIT_ARCHER("nether/spirit/spirit_archer/0", Kind.SPIRIT_ARCHER, 1500, 0, 20, 200, 0),
    SOUL("nether/spirit/soul/0", Kind.SOUL, 1000, 10, 25, 50, 200),
    DROPSHIP_1("remains/dropship/1", Kind.DROPSHIP, 6000, 0, 0, 100, 100),
    DROPSHIP_LEFT("remains/dropship/l", Kind.DROPSHIP, 6000, 0, 0, 100, 100),
    DROPSHIP_RIGHT("remains/dropship/r", Kind.DROPSHIP, 6000, 0, 0, 100, 100),
    DROPSHIP_MIDDLE("remains/dropship/m", Kind.DROPSHIP, 6000, 0, 0, 100, 100),
    GUARDIAN_BLAZE("nether/guardian/blaze/0", Kind.BLAZE, 1000, 0, 0, 200, 100);

    enum Kind { FIRE_ZOMBIE, SKELETON, GUARD, FLAME, BOMBER, DROPSHIP, BLAZE, MAGMA, MAGMA_BOSS, SOUL_FIRE, STRAY, WARPED_GUARD, SOUL_FLAME, TELEPORTER, MELT, ASH_SKELETON, ASH_WIZARD, SUICIDE, METEOR, ASHES, SPIRIT_GHAST, FOLLOWER, ANNIHILATE, SPIRIT_ARCHER, SOUL }

    private static final Map<String, NetherSpec> BY_ID = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(spec -> spec.id, Function.identity()));
    final String id;
    final Kind kind;
    final int health;
    final double attack;
    final int speed;
    final int critical;
    final int resistance;

    NetherSpec(String id, Kind kind, int health, double attack, int speed, int critical, int resistance) {
        this.id = id;
        this.kind = kind;
        this.health = health;
        this.attack = attack;
        this.speed = speed;
        this.critical = critical;
        this.resistance = resistance;
    }

    boolean playsDeathAnimation() {
        return switch (kind) {
            case FIRE_ZOMBIE, SKELETON, GUARD, BOMBER, SOUL_FIRE, STRAY, WARPED_GUARD,
                    MELT, ASH_SKELETON, FOLLOWER, ANNIHILATE, SPIRIT_ARCHER -> true;
            default -> false;
        };
    }

    boolean floating() { return kind == Kind.BLAZE || kind == Kind.DROPSHIP || kind == Kind.SPIRIT_GHAST; }

    boolean acceptsFireMarks() { return kind != Kind.METEOR && kind != Kind.SPIRIT_GHAST; }

    boolean fireAspect() {
        return switch (kind) {
            case FIRE_ZOMBIE, FLAME, SOUL_FIRE, SOUL_FLAME -> true;
            default -> false;
        };
    }

    FireElement innateElement() {
        return switch (kind) {
            case FIRE_ZOMBIE, SKELETON, GUARD, FLAME -> FireElement.CRIMSON;
            case SOUL_FIRE, STRAY, WARPED_GUARD, SOUL_FLAME, TELEPORTER -> FireElement.WARPED;
            case MELT, ASH_SKELETON, ASH_WIZARD, SUICIDE, ASHES -> FireElement.ASHES;
            case FOLLOWER, ANNIHILATE, SPIRIT_ARCHER, SOUL -> FireElement.SPIRIT;
            default -> null;
        };
    }

    boolean resistantToInstantKill() { return kind == Kind.DROPSHIP || kind == Kind.MAGMA_BOSS || kind == Kind.FOLLOWER || kind == Kind.ANNIHILATE; }
    int variant() { return id.charAt(id.length() - 1) - '0'; }
    static NetherSpec from(String id) { return BY_ID.get(id); }
}
