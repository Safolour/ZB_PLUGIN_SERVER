package zb.pl.map.guardian;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import zb.pl.weapon.GunRayAim;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GuardianEyeTest {
    @Test
    void aimsFromTheStandAndStartsHigherWithoutChangingTheBeamAngle() {
        Vec3d target = GuardianEye.ORIGIN.add(10, -4, 0);
        var beam = GuardianEye.Beam.toward(target);
        assertEquals(new Vec3d(300.5, 103.5, 150.5), beam.sample(0));
        assertEquals(new Vec3d(300.5, 110, 120.5), GuardianEncounter.BACKGROUND_BOLT);
        var commandDirection = GunRayAim.lookAt(GuardianEye.ORIGIN, target).forward();
        assertEquals(beam.sample(0).add(commandDirection.multiply(0.5)), beam.sample(1));
        assertEquals(beam.sample(0).add(commandDirection.multiply(25)), beam.sample(GuardianEye.BEAM_SAMPLES - 1));
    }
}
