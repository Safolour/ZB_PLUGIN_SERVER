package zb.pl.mob.boss;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GolemMissileTest {
    @Test void usesTheOldHeadingBeforeChangingItsClimb() {
        var start = new GolemMissile.Pose(Vec3d.ZERO, 0, 0);
        var destination = new Vec3d(8, 0, 20);
        var first = start.advance(1, destination, false);
        assertEquals(0.5, first.position().z, 0.00001);
        assertEquals(0, first.position().y, 0.00001);
        assertEquals(-15, first.pitch());
        var p = first;
        for (int i = 2; i <= 12; ++i) p = p.advance(i, destination, false);
        assertEquals(-90, p.pitch());
    }

    @Test void curveUsesAnOffsetGuidePointAndStopsTrackingAfterTick25() {
        var p = new GolemMissile.Pose(Vec3d.ZERO, 0, 0);
        var target = new Vec3d(20, 0, 1);
        var tracked = p.advance(13, target, false);
        assertEquals(0.2236068, tracked.position().x, 0.0002);
        assertEquals(0.4472136, tracked.position().z, 0.0002);
        assertEquals(tracked.position(), p.advance(1, target, true).position());
        var end = tracked.advance(26, target, true);
        assertEquals(0.75, end.position().distanceTo(tracked.position()), 0.00001);
        assertEquals(tracked.yaw(), end.yaw());
        assertEquals(tracked.pitch(), end.pitch());
    }
}
