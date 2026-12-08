package zb.pl.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.junit.jupiter.api.Test;

class AuthoredLaunchTest {
    @Test
    void reproducesTheSumOfTheOriginalClientKnockbackPackets() {
        expect(new Vec3i(7907, -40996, 74421), new Vec3d(299, 92.5, 147.3), 0.791147530, -4.098565752, 7.439884915);
        expect(new Vec3i(-46093, -55996, -15579), new Vec3d(297.2, 92, 144.3), -4.606056894, -5.595608153, -1.556489847);
        expect(new Vec3i(30723, -34804, 11099), new Vec3d(301.85, 92, 145.5), 3.071241863, -3.479211409, 1.109215511);
        expect(new Vec3i(-54777, -19804, 65099), new Vec3d(299, 92.5, 147.3), -5.479032976, -1.980580099, 6.511604859);
    }

    @Test
    void retainsTheSumOfBothLavaLaunchBursts() {
        expect(new Vec3i(0, 12_500, 0), new Vec3d(307.4, 92.68, 148.5),
                0.000119869415539,
                1.25028332188305,
                0);
    }

    @Test
    void retainsTheLastBurstRoundingEvenWhenTheInputCancelsOut() {
        expect(Vec3i.ZERO, new Vec3d(299, 92.5, 147.3), 0.0008378509434577852, 0, 0);
    }

    private static void expect(Vec3i units, Vec3d at, double x, double y, double z) {
        Vec3d velocity = AuthoredLaunch.velocity(units, at, 1.62f);
        assertEquals(x, velocity.x, 1e-8);
        assertEquals(y, velocity.y, 1e-8);
        assertEquals(z, velocity.z, 1e-8);
    }
}
