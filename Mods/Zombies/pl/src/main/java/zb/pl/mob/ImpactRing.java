package zb.pl.mob;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.util.math.Vec3d;

/** Shared directions of Nether particle rings and spirals. */
final class ImpactRing {
    static final double[][] BODY_SPIRAL = {
            {0, -.5, .1, .49}, {-.2, -.46, .29, .4}, {-.37, -.33, .43, .25}, {-.48, -.15, .5, .05},
            {-.5, .05, .48, -.15}, {-.43, .25, .37, -.33}, {-.29, .4, .2, -.46}, {-.1, .49, 0, -.5}
    };
    static final List<Vec3d> DIRECTIONS = directions(31, 2.5);

    static List<Vec3d> directions(int intervals, double radius) {
        return IntStream.rangeClosed(0, intervals).mapToObj(sample -> {
            double angle = Math.TAU * sample / intervals;
            return new Vec3d(Math.round(-100 * radius * Math.sin(angle)) / 100.0, 0,
                    Math.round(-100 * radius * Math.cos(angle)) / 100.0);
        }).toList();
    }

    private ImpactRing() { }
}
