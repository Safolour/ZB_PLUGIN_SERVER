package zb.pl.player;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.text.Text;
import org.junit.jupiter.api.Test;

class SkillDamageTest {
    @Test
    void queueTakesHurtTimeAtSubmissionAndTicksAnIndependentCountdown() {
        var hit = QueuedSkillDamage.Hit.submit(null, 90, null, 3);
        assertFalse(hit.ready());
        hit = hit.advance();
        assertEquals(2, hit.remainingTicks());
        assertFalse(hit.advance().ready());
        var ready = hit.advance().advance();
        assertTrue(ready.ready());
        assertSame(ready, ready.advance(), "a resisted settlement stays ready for the next tick");
    }

    @Test
    void weakerAndTiedSkillsRefreshTheTimerWithoutTakingTheCause() {
        var bomb = Text.literal("bomb");
        var ring = Text.literal("ring");
        var hit = QueuedSkillDamage.Hit.submit(null, 110, bomb, 1);
        hit = QueuedSkillDamage.Hit.submit(hit, 90, ring, 8);
        assertEquals(110, hit.tenths());
        assertSame(bomb, hit.cause());
        assertEquals(8, hit.remainingTicks());
        hit = QueuedSkillDamage.Hit.submit(hit, 110, ring, 2);
        assertSame(bomb, hit.cause());
        assertEquals(2, hit.remainingTicks());
        hit = QueuedSkillDamage.Hit.submit(hit, 120, ring, 0);
        assertEquals(120, hit.tenths());
        assertSame(ring, hit.cause());
        assertTrue(hit.ready());
        assertNull(QueuedSkillDamage.Hit.submit(null, 0, ring, 8));
    }

    @Test
    void armorBlockPerkAndMultiplierTruncateSeparately() {
        assertEquals(120, SkillDamage.afterDefenses(120, 0, 0, false, 0, 100));
        assertEquals(38, SkillDamage.afterDefenses(120, 20, 8, false, 0, 100));
        assertEquals(7, SkillDamage.afterDefenses(120, 20, 8, true, 20, 50));
        assertEquals(0, SkillDamage.afterDefenses(120, 20, 8, true, 20, 0));
        assertEquals(11, SkillDamage.afterDefenses(25, 15, 0, false, 0, 100));
    }

    @Test
    void goldIsSpentBeforeRedAndBothCountForTheDownThreshold() {
        assertEquals(new SkillDamage.Debit(false, 30, 0), SkillDamage.debit(10f, 350, 30));
        assertEquals(new SkillDamage.Debit(false, 35, 29), SkillDamage.debit(10f, 350, 64));
        assertEquals(new SkillDamage.Debit(true, 0, 0), SkillDamage.debit(10f, 359, 135));
    }
}
