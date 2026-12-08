package zb.pl.mob.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.junit.jupiter.api.Test;

class LamdaMeleeTest {
    private static final LamdaPose BODY = new LamdaPose(new Vec3d(300.5, 92, 143.5), 25, 0);

    @Test
    void sweepsUsePublishedLocatorsAndFixedPointKnuckles() {
        var arm = new LamdaArm(BODY);
        arm.play("attack");
        // The skill update reads the locator before that tick's frame is published.
        for (int beat = 1; beat < 20; beat++) arm.advance();
        var first = arm.fist();
        for (int beat = 20; beat < 25; beat++) arm.advance();
        var second = arm.fist();
        assertEquals(new Vec3i(7907, -40996, 74421), LamdaMelee.launch(new Vec3d(299, 92.5, 147.3), first.at()));
        assertEquals(new Vec3i(-46093, -55996, -15579), LamdaMelee.launch(new Vec3d(297.2, 92, 144.3), first.at()));
        assertEquals(new Vec3i(30723, -34804, 11099), LamdaMelee.launch(new Vec3d(301.85, 92, 145.5), second.at()));
        assertEquals(new Vec3i(-54777, -19804, 65099), LamdaMelee.launch(new Vec3d(299, 92.5, 147.3), second.at()));
    }

    @Test
    void bodyAnimatesFromPublishedFramesAndDeathRestartsTheLocator() {
        var arm = new LamdaArm(BODY);
        arm.play("walk_start");
        for (int frame = 0; frame < 21; frame++) arm.advance();
        var walking = arm.fist().at();
        assertNotEquals(BODY.at(), walking);

        // The old selector targets the Chaos Golem root, so Lamda's loop pose is held.
        for (int tick = 0; tick < 40; tick++) arm.advance();
        assertEquals(walking, arm.fist().at());

        arm.play("attack");
        for (int frame = 0; frame < 19; frame++) arm.advance();
        assertTrue(Math.abs(arm.fist().at().squaredDistanceTo(walking)) > 0.01);
        arm.play("death");
        arm.advance();
        var reset = arm.fist().at();
        assertTrue(Math.abs(reset.squaredDistanceTo(walking)) > 0.01);
        for (int frame = 0; frame < 40; frame++) arm.advance();
        var end = arm.fist().at();
        assertTrue(Math.abs(end.y - reset.y) > 0.5);
    }

    @Test
    void coordinatesAreFlooredBeforeSubtractingEvenWestOfOrigin() {
        var launch = LamdaMelee.launch(new Vec3d(-0.01 / 30_000, 5.8 / 30_000, -3.1 / 30_000),
                new Vec3d(-0.99 / 30_000, 5.1 / 30_000, -2.9 / 30_000));
        assertEquals(new Vec3i(0, 5000, -1), launch);
    }
}
