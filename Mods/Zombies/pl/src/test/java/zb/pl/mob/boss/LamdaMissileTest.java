package zb.pl.mob.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

class LamdaMissileTest {
    @Test
    void allTwentyFourShotsUseTheAuthoredHandAndTick() {
        assertEquals(List.of(30, 36, 42, 48, 54, 60, 66, 72, 78, 84, 90, 96), shots(-1));
        assertEquals(List.of(33, 39, 45, 51, 57, 63, 70, 76, 82, 88, 94, 100), shots(1));
    }

    @Test
    void theTwentiethStepStillSteersBeforeTheMissileCoasts() {
        var start = new LamdaOrdnance.MissilePose(Vec3d.ZERO, 0, 0);
        var target = new Vec3d(7.5, 2, 8.5);
        var lastTurn = start.advance(20, target);
        assertNotEquals(start.yaw(), lastTurn.yaw());
        assertEquals(lastTurn.offset(0.7), lastTurn.advance(21, target).at());
        assertEquals(lastTurn.yaw(), lastTurn.advance(21, target).yaw());
        assertEquals(lastTurn.pitch(), lastTurn.advance(21, target).pitch());
    }

    private static List<Integer> shots(int hand) {
        return IntStream.rangeClosed(0, 140).filter(tick -> LamdaBoss.missileHand(tick) == hand).boxed().toList();
    }
}
