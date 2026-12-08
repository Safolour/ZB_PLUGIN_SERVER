package zb.pl.map.firelord.escape;

import java.util.List;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class EscapeShootersTest {
    @Test
    void fartherInRangeParticipantSelectsLeadWhileDistantOneDoesNot() {
        var source = new Vec3d(300, 106, 190);
        var near = source.add(7, 0, 0);
        assertEquals(15, EscapeShooters.leadTicks(source, List.of(near, source.add(32.01, 0, 0))));
        assertEquals(55, EscapeShooters.leadTicks(source, List.of(near, source.add(26, 0, 0))));
        assertEquals(25, EscapeShooters.leadTicks(source, List.of(near, source.add(0, 10, 0))));
        assertEquals(55, EscapeShooters.leadTicks(source, List.of(source.add(32, 0, 0))));
    }

    @Test
    void tracksOldThousandthsAndCapsEachHorizontalAxisIndependently() {
        var feet = new Vec3d(300.0008, 100, 0.0001);
        var first = EscapeShooters.PositionSample.at(feet.add(0, 0, -0.0006), null);
        var second = EscapeShooters.PositionSample.at(feet, first);
        assertEquals(0, second.dx());
        assertEquals(1, second.dz());
        assertEquals(feet.add(0, 1.2, 0.055), second.aim(feet, 55));

        var shifted = feet.add(2.5, 4, -5);
        var third = EscapeShooters.PositionSample.at(shifted, second);
        assertEquals(600, third.dx());
        assertEquals(-600, third.dz());
        assertEquals(shifted.add(9, 1.2, -9), third.aim(shifted, 15));
    }
}
