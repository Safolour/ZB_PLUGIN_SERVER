package zb.pl.map.guardian;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CrimsonShockwaveTest {
    @Test
    void ringsGrowAcrossTheArenaAndLeaveAProtectedCenter() {
        assertEquals(new GuardianRingBand(0, 0), CrimsonShockwave.shell(10));
        assertEquals(new GuardianRingBand(0, 5), CrimsonShockwave.shell(20));
        assertEquals(new GuardianRingBand(3, 10), CrimsonShockwave.shell(30));
        var shell = CrimsonShockwave.shell(30);
        assertTrue(shell.contains(Vec3d.ZERO, new Vec3d(3, 0, 0)));
        assertTrue(shell.contains(Vec3d.ZERO, new Vec3d(0, 0, 10)));
        assertFalse(shell.contains(Vec3d.ZERO, new Vec3d(1, 0, 2)));
        assertFalse(shell.contains(Vec3d.ZERO, new Vec3d(8, 0.2, 6)));
    }
}
