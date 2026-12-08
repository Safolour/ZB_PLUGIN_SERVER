package zb.pl.map.firelord;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

final class FirelordSunflareTest {
    @Test
    void usesHorizontalFlooredHundredthsAtTheBoundary() {
        var body = new Vec3d(299.994, 92, 149.994);
        assertTrue(FirelordSunflare.inside(body, new Vec3d(306.999, 110, 149.999)));
        assertFalse(FirelordSunflare.inside(body, new Vec3d(307.001, 90, 149.999)));
    }

    @Test
    void rejectsCornersAndBoundsEachAxisBeforeSquaring() {
        var body = new Vec3d(0.009, 92, 0.009);
        assertTrue(FirelordSunflare.inside(body, new Vec3d(4.201, 92, 5.601)));
        assertFalse(FirelordSunflare.inside(body, new Vec3d(4.211, 92, 5.601)));
        assertFalse(FirelordSunflare.inside(body, new Vec3d(-21474836.48, 92, 0)));
    }
}
