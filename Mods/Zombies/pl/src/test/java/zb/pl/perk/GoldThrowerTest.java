package zb.pl.perk;

import zb.pl.perk.GoldThrower;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import zb.pl.weapon.Gun;

import static org.junit.jupiter.api.Assertions.*;

class GoldThrowerTest {
    @Test void reducesTheMultipliedRewardWithUpwardRounding() {
        assertEquals(90, GoldThrower.percent(11));
        assertEquals(9, GoldThrower.cutReward(16, GoldThrower.percent(4)));
        assertEquals(13, GoldThrower.cutReward(15, GoldThrower.percent(1)));
        assertEquals(-3, GoldThrower.cutReward(-3, GoldThrower.percent(4)));
        assertEquals(1, GoldThrower.normalFeeBase(0));
        assertEquals(15, GoldThrower.normalFeeBase(-15));
    }

    @Test void roundsMixedMissesOnceAcrossTheVolley() {
        var volley = new GoldThrower.Volley();
        assertEquals(4, volley.add(320));
        assertEquals(3, volley.add(320));
        assertEquals(3, volley.add(320));
        assertEquals(3, volley.add(320));
        assertEquals(3, volley.add(320));
        assertEquals(0, volley.add(0));
    }

    @Test void onlyTheLastProjectilePartCanChargeAndASingleHitWaivesIt() {
        var allMissed = new GoldThrower.Shot(UUID.randomUUID(), 10, false);
        allMissed.reserve(3);
        assertFalse(allMissed.finishPart());
        assertFalse(allMissed.finishPart());
        assertFalse(allMissed.finishPart());
        assertTrue(allMissed.finishPart());
        assertFalse(allMissed.finishPart());

        var splitHit = new GoldThrower.Shot(UUID.randomUUID(), 10, false);
        splitHit.reserve(1);
        assertFalse(splitHit.finishPart());
        splitHit.hit();
        assertFalse(splitHit.finishPart());
    }

    @Test void usesTheAuthoredGoldenFamiliesAndCapsDropChance() {
        assertTrue(GoldThrower.golden(Gun.ULTIMATE_FLAMETHROWER));
        assertTrue(GoldThrower.golden(Gun.ULTIMATE_MAGNUM));
        assertTrue(GoldThrower.golden(Gun.ULTIMATE_GOLD_DIGGER_V));
        assertTrue(GoldThrower.golden(Gun.ULTIMATE_RAINBOW_RIFLE_III));
        assertTrue(GoldThrower.golden(Gun.ULTIMATE_SUMMER));
        assertFalse(GoldThrower.golden(Gun.ULTIMATE_RAINBOW_SHOTGUN));
        assertFalse(GoldThrower.golden(Gun.AURORA));
        assertEquals(75, GoldThrower.dropChance(0, 0));
        assertEquals(112, GoldThrower.dropChance(1, 2));
        assertEquals(150, GoldThrower.dropChance(3, 2));
    }
}
