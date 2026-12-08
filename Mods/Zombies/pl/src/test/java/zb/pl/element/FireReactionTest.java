package zb.pl.element;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FireReactionTest {
    @Test
    void sourceChangesEffectWithoutChangingTheUnorderedPair() {
        for (var first : FireElement.values()) for (var second : FireElement.values()) {
            for (boolean player : new boolean[]{false, true}) {
                for (boolean fromPlayer : new boolean[]{false, true}) {
                    assertEquals(FireReaction.resolve(first, second, player, fromPlayer),
                            FireReaction.resolve(second, first, player, fromPlayer));
                }
            }
        }
        var hostile = FireReaction.resolve(FireElement.ASHES, FireElement.SPIRIT, true, false);
        assertEquals(50, hostile.damage());
        assertEquals(FireElement.WARPED, hostile.particles());
        assertTrue(hostile.effects().contains(FireReaction.Effect.ROTATE));
        var friendly = FireReaction.resolve(FireElement.ASHES, FireElement.SPIRIT, true, true);
        assertEquals(8, friendly.healing());
        assertEquals(FireElement.CRIMSON, friendly.particles());
        assertTrue(friendly.effects().contains(FireReaction.Effect.PURIFY));
        assertTrue(FireReaction.resolve(FireElement.ASHES, FireElement.CRIMSON, false, false)
                .effects().contains(FireReaction.Effect.NO_GOLD));
    }

    @Test
    void chargesThrottleIntakeAndPreserveBothSourcesAcrossTheReaction() {
        var charge = new FireCharge(false);
        charge.add(FireElement.ASHES, FireCharge.Source.MOB);
        charge.add(FireElement.SPIRIT, FireCharge.Source.PLAYER);
        for (int i = 0; i < 4; i++) assertNull(charge.tick(null, false));
        assertEquals(FireElement.ASHES, charge.first().element());
        charge.add(FireElement.CRIMSON, FireCharge.Source.PLAYER);
        for (int i = 0; i < 4; i++) assertNull(charge.tick(null, false));
        var pair = charge.tick(null, false);
        assertNotNull(pair);
        assertEquals(FireElement.CRIMSON, pair.second().element());
        assertTrue(pair.fromPlayer());
        assertNull(charge.first());
        charge.add(FireElement.SPIRIT, FireCharge.Source.MOB);
        assertNull(charge.first());
    }

    @Test
    void nearExpiryAMobReactsAndAPlayerDropsTheNewestMark() {
        var player = new FireCharge(false);
        player.add(FireElement.ASHES, FireCharge.Source.MOB);
        var mob = new FireCharge(true);
        for (int tick = 0; tick < 4; tick++) mob.tick(FireElement.ASHES, true);
        for (int tick = 0; tick < 198; tick++) {
            assertNull(player.tick(null, false));
            assertNull(mob.tick(FireElement.ASHES, true));
        }
        player.add(FireElement.CRIMSON, FireCharge.Source.PLAYER);
        mob.add(FireElement.CRIMSON, FireCharge.Source.PLAYER);
        for (int tick = 0; tick < 4; tick++) {
            assertNull(player.tick(null, false));
            assertNull(mob.tick(FireElement.ASHES, true));
        }
        assertEquals(FireElement.ASHES, player.first().element());
        assertNull(player.tick(null, false));
        var pair = mob.tick(FireElement.ASHES, true);
        assertNotNull(pair);
        assertEquals(FireElement.ASHES, pair.first().element());
        assertEquals(FireElement.CRIMSON, pair.second().element());
        assertTrue(pair.fromPlayer());
    }

    @Test
    void loneMarkExpiresAndAnInnateMobSeedsItsOwnElement() {
        var player = new FireCharge(false);
        player.add(FireElement.ASHES, FireCharge.Source.MOB);
        for (int tick = 0; tick < 199; tick++) player.tick(null, false);
        assertNotNull(player.first());
        player.tick(null, false);
        assertTrue(player.idle());

        var mob = new FireCharge(true);
        for (int tick = 0; tick < 4; tick++) mob.tick(FireElement.WARPED, true);
        assertEquals(new FireCharge.Mark(FireElement.WARPED, FireCharge.Source.MOB), mob.first());
    }
}
