package zb.pl.map;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

class ObserverEyesTest {
    @Test
    void beamSamplesTheEyeAndOneHundredStepsThroughOpenSpace() {
        List<Integer> points = trace(x -> false, new ArrayList<>());
        assertEquals(101, points.size());
        assertEquals(0, points.getFirst());
        assertEquals(100, points.getLast());
    }

    @Test
    void eachSolidCellRestartsTheSixOpenSamplesEvenAcrossAGap() {
        var impacts = new ArrayList<Integer>();
        List<Integer> points = trace(x -> x == 2 || x == 3 || x == 8 || x == 15, impacts);
        assertEquals(List.of(2, 3, 8), impacts);
        assertEquals(14, points.getLast());
    }

    @Test
    void aLateWallExtendsTheRayBeyondOneHundredSteps() {
        var impacts = new ArrayList<Integer>();
        List<Integer> points = trace(x -> x == 99 || x == 104, impacts);
        assertEquals(List.of(99, 104), impacts);
        assertEquals(110, points.getLast());
    }

    private static List<Integer> trace(Predicate<Integer> solid, List<Integer> impacts) {
        var points = new ArrayList<Integer>();
        ObserverEyes.trace(Vec3d.ZERO, new Vec3d(1, 0, 0), point -> solid.test((int) point.x), (point, blocked) -> {
            int x = (int) point.x;
            points.add(x);
            if (blocked) impacts.add(x);
        });
        return points;
    }
}
