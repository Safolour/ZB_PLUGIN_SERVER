package zb.pl.map.guardian;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GuardianAimTest {
    @Test
    void horizontalFrameUsesTheOriginalLeftAndForwardAxes() {
        assertEquals(0, new Vec3d(1, 2, 3).distanceTo(new GuardianAim(0, 0).offset(1, 2, 3)), 1e-6);
        assertEquals(0, new Vec3d(-3, 2, 1).distanceTo(new GuardianAim(90, 0).offset(1, 2, 3)), 1e-6);
    }

    @Test
    void raisedTargetsAffectPitchWithoutChangingYaw() {
        var aim = GuardianAim.toward(new Vec3d(300, 90, 150), new Vec3d(310, 100, 150));
        assertEquals(-90, aim.yaw(), 0.002);
        assertEquals(-45, aim.pitch(), 0.002);
        var forward = aim.offset(0, 0, 0.5);
        assertEquals(0.35355, forward.x, 0.0001);
        assertEquals(0.35355, forward.y, 0.0001);
        assertEquals(0, forward.z, 0.0001);
    }
}
