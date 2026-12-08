package zb.pl.weapon;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.particle.AbstractDustParticleEffect;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.CheckedRandom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlueprintRollTest {
    @Test
    void statsUnlockAtTheAuthoredHalfAndThreeQuarterSteps() {
        var baseline = BlueprintRoll.roll(new FixedQuality(70), 0, 400);
        var quarter = BlueprintRoll.roll(new FixedQuality(70), 100, 400);
        var halfway = BlueprintRoll.roll(new FixedQuality(70), 200, 400);
        var threeQuarters = BlueprintRoll.roll(new FixedQuality(70), 300, 400);
        assertEquals(List.of(0, 250, 500, 750), List.of(baseline.progress(), quarter.progress(), halfway.progress(), threeQuarters.progress()));
        assertEquals(List.of(9, 9, 12, 14), List.of(baseline.lines().size(), quarter.lines().size(), halfway.lines().size(), threeQuarters.lines().size()));
        assertEquals(2, threeQuarters.pellets());
        assertEquals(3, threeQuarters.delay());
        assertEquals(1, threeQuarters.additional());
        assertEquals("§a3§r", argument(line(threeQuarters, "14"), 0));
        assertEquals("§a2§r", argument(line(threeQuarters, "13"), 0));
        assertEquals("§a6.0§r", argument(line(halfway, "16"), 0));
        assertEquals("§a1.5§r", argument(line(halfway, "17"), 0));
        assertEquals("§a-0.1§r", argument(line(BlueprintRoll.roll(new FixedQuality(49), 25, 100), "10"), 0));
        assertEquals(0.7f, ((AbstractDustParticleEffect) threeQuarters.particle()).getScale());
    }

    @Test
    void completeBlueprintRollRoundTripsForSavedKits() {
        var original = BlueprintRoll.roll(new FixedQuality(73), 301, 400);
        var encoded = original.encode();
        var restored = BlueprintRoll.decode(encoded, original.lines());

        assertEquals(encoded, restored.encode());
        assertEquals(original.lines(), restored.lines());
        var itemLore = new java.util.ArrayList<Text>();
        for (int i = 0; i < 4; i++) itemLore.add(Text.empty());
        itemLore.add(Text.empty());
        itemLore.addAll(original.lines());
        itemLore.add(Text.empty());
        itemLore.add(Text.empty());
        itemLore.add(Text.empty());
        assertEquals(original.lines(), BlueprintRoll.linesFromItemLore(itemLore));
        assertEquals(original.ammo(), restored.ammo());
        assertEquals(original.clip(), restored.clip());
        assertEquals(original.interval(), restored.interval());
        assertEquals(original.reload(), restored.reload());
        assertEquals(original.sound(), restored.sound());
        assertEquals(original.pitch(), restored.pitch());
    }

    @Test
    void qualityPassesThroughYellowAndGreenOnTheWayToCyan() {
        int[] qualities = {1, 25, 50, 60, 75, 76, 90, 100};
        int[] colors = {0xff0500, 0xff7f00, 0xffff00, 0x99ff00, 0x00ff00, 0x00ff0a, 0x00ff99, 0x00ffff};
        for (int i = 0; i < qualities.length; i++) {
            var percentage = BlueprintRoll.percent(qualities[i]);
            assertEquals(colors[i], percentage.getStyle().getColor().getRgb());
            assertFalse(percentage.getStyle().isItalic());
        }
    }

    @Test
    void crosshairOffsetAndEachPelletRollInHundredths() {
        var blueprint = BlueprintRoll.roll(new FixedQuality(70), 200, 400);
        var random = new CheckedRandom(0) {
            final ArrayDeque<Integer> offsets = new ArrayDeque<>(List.of(7, 9, 25, -50, -50, 25));

            @Override public int nextBetween(int min, int max) {
                int expectedBound = offsets.size() >= 5 ? 75 : 300;
                assertEquals(-expectedBound, min);
                assertEquals(expectedBound, max);
                return offsets.removeFirst();
            }
        };
        var eyes = new Vec3d(302.5, 94.62, 153.5);
        var rays = blueprint.aim(eyes, 0, 0, random);
        assertEquals(2, rays.size());
        assertTrue(rays.get(0).first().getZ() > 0.99);
        assertTrue(rays.get(0).first().getX() < 0 && rays.get(0).first().getY() > 0);
        assertTrue(rays.get(1).first().getX() > 0 && rays.get(1).first().getY() < 0);
        assertEquals(GunRayAim.facing(eyes, rays.getFirst().first()).forward(), rays.getFirst().forward());
    }

    private static Text line(BlueprintRoll roll, String id) {
        return roll.lines().stream().filter(text -> content(text).getKey().equals("zb.item.gun.blueprint.lore." + id)).findFirst().orElseThrow();
    }

    private static String argument(Text text, int index) {
        return ((Text) content(text).getArgs()[index]).getString();
    }

    private static TranslatableTextContent content(Text text) {
        return (TranslatableTextContent) text.getContent();
    }

    private static final class FixedQuality extends CheckedRandom {
        private final int quality;

        FixedQuality(int quality) {
            super(41);
            this.quality = quality;
        }

        @Override public int nextBetween(int min, int max) {
            return max == 1000 ? Math.max(min, quality * 10) : super.nextBetween(min, max);
        }

        @Override public int nextInt(int bound) {
            return bound == 1000 ? 999 : super.nextInt(bound);
        }
    }
}
