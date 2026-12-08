package zb.pl.weapon;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GunHitboxTest {
    private static final Box BODY = new Box(10, 20, 30, 11, 22, 31);

    @Test void ordinarySamplesExpandOnlyHorizontallyWithStrictContact() {
        assertTrue(touches(9.813, 21, 30.5, false, false));
        assertFalse(touches(9.8125, 21, 30.5, false, false));
        assertTrue(touches(10.5, 21.99, 31.18, false, false));
        assertFalse(touches(10.5, 22, 30.5, false, false));
        assertFalse(touches(10.5, 19.99, 30.5, false, false));
    }

    @Test void smallSamplesUseTheAuthoredAsymmetricXAndSymmetricZ() {
        assertTrue(touches(9.501, 20.5, 30.5, true, false));
        assertFalse(touches(9.50, 20.5, 30.5, true, false));
        assertTrue(touches(11.312, 20.5, 30.5, true, false));
        assertFalse(touches(11.3125, 20.5, 30.5, true, false));
        assertTrue(touches(10.5, 20.5, 29.688, true, false));
        assertFalse(touches(10.5, 20.5, 29.6875, true, false));
    }

    @Test void giantContactExtendsOverButNeverUnderTheBody() {
        assertTrue(touches(10.5, 25.99, 30.5, false, true));
        assertFalse(touches(10.5, 26, 30.5, false, true));
        assertFalse(touches(10.5, 20, 30.5, false, true));
        assertFalse(touches(10.5, 22.01, 30.5, false, false));
    }

    @Test void titanContactExtendsAboveItsOrdinaryHeadRegion() {
        var box = new Box(0, 0, 0, 3.6, 11.7, 3.6);
        var forward = new Vec3d(0, 0, 1);
        var lowerHead = new Vec3d(1.8, 1.54, 1.8);
        var aboveBody = new Vec3d(1.8, 12.7, 1.8);
        assertTrue(GunHitbox.touches(aboveBody, box, false, true));
        assertTrue(GunHitbox.headshot(lowerHead, forward, box, false, false));
        assertFalse(GunHitbox.headshot(lowerHead, forward, box, false, true));
        assertFalse(GunHitbox.headshot(aboveBody, forward, box, false, false));
        assertTrue(GunHitbox.headshot(aboveBody, forward, box, false, true));
    }

    @Test void headProbesReachIntoTheHitboxAndUseTheBabyHeight() {
        Vec3d forward = new Vec3d(0, 0, 1);
        assertTrue(GunHitbox.headshot(new Vec3d(10.5, 21.501, 29.8), forward, BODY, false, false));
        assertFalse(GunHitbox.headshot(new Vec3d(10.5, 21.5, 30), forward, BODY, false, false));
        assertTrue(GunHitbox.headshot(new Vec3d(10.5, 20.721, 30), forward, BODY, true, false));
        assertFalse(GunHitbox.headshot(new Vec3d(9.7, 20.9, 30), forward, BODY, true, false));
        assertTrue(GunHitbox.headshot(new Vec3d(10.5, 21.44, 30), new Vec3d(0, 0.12, 0.99), BODY, false, false));
    }

    @Test void inclinedShotExceptionDependsOnTheHitTarget() {
        Vec3d shooterEye = new Vec3d(0.5, 1, 0.5);
        Vec3d look = Vec3d.fromPolar(-5, 0);
        assertTrue(GunHitbox.suppressesRisingHeadshot(new Vec3d(0.5, 0, 7.5), shooterEye, look));
        assertFalse(GunHitbox.suppressesRisingHeadshot(new Vec3d(0.5, 0, 1.7), shooterEye, look));
    }

    @Test void straightRayRetainsBothAuthoredFacingSteps() {
        var eye = new Vec3d(300.5, 130.22, 145.5);
        var aim = GunRayAim.straight(eye, 0, -5);
        assertEquals(0.08703900873661041, aim.first().y, 1e-12);
        assertEquals(0.08694349974393845, aim.forward().y, 1e-12);
        assertEquals(9.551075345370919e-5, aim.forward().x, 1e-12);
    }

    @Test void elevatedPelletUsesTheLocalOffsetAndBothFacingSteps() {
        var eye = new Vec3d(300.5, 147.62000000476837, 145.5);
        var aim = GunRayAim.spread(eye, 37.5f, -17.25f, 0.0625, 0.0625);
        var firstSmoke = eye.add(aim.forward().multiply(2.0));
        assertEquals(299.4632318019867, firstSmoke.x, 1e-12);
        assertEquals(148.32958215475082, firstSmoke.y, 1e-12);
        assertEquals(147.05615079402924, firstSmoke.z, 1e-12);
    }

    @Test void musicGunKeepsTheUnequalSelectorHalves() {
        var box = new Box(0, 0, 0, 0.6, 1.95, 0.6);
        var leading = GunHitbox.musicSide(new Vec3d(0.3, 1, -0.7), box, false, false);
        assertTrue(leading.first());
        assertFalse(leading.second());
        var trailing = GunHitbox.musicSide(new Vec3d(0.3, 0, 0.3), box, false, false);
        assertFalse(trailing.first());
        assertTrue(trailing.second());
    }

    @Test void musicGunRoundsTheOriginalReflectedYawAndPitch() {
        assertEquals(new GunRayAim.Rotation(87, 0),
                MusicGunRay.reflect(new GunRayAim.Rotation(-87.30836f, 0), MusicGunRay.X));
        assertEquals(new GunRayAim.Rotation(11.991547f, -29),
                MusicGunRay.reflect(new GunRayAim.Rotation(11.991547f, 28.625858f), MusicGunRay.Y));
        assertEquals(new GunRayAim.Rotation(-179.9946f, 0),
                MusicGunRay.reflect(new GunRayAim.Rotation(-0.0054855347f, 0), MusicGunRay.Z));
        assertEquals(new GunRayAim.Rotation(135, 0),
                MusicGunRay.reflect(new GunRayAim.Rotation(-45.005497f, 0), MusicGunRay.X | MusicGunRay.Z));
    }

    @Test void rayChecksOpaqueCellsBetweenTwoOpenSamples() {
        var from = new Vec3d(0.80, 4.5, 0.94);
        var to = from.add(0.354, 0, 0.354);
        var corner = new BlockPos(0, 4, 1);
        assertTrue(WeaponBlocks.crossesBlockedCell(from, to, corner::equals));
        assertTrue(WeaponBlocks.crossesBlockedCell(to, from, corner::equals));
        assertFalse(WeaponBlocks.crossesBlockedCell(from, to, new BlockPos(1, 4, 0)::equals));
    }

    @Test void rayChecksBothEndsAndItsStartingCell() {
        var from = new Vec3d(0.5, 4.5, 0.9);
        var wall = new BlockPos(0, 4, 1);
        assertTrue(WeaponBlocks.crossesBlockedCell(from, from.add(0, 0, 0.5), wall::equals));
        assertTrue(WeaponBlocks.crossesBlockedCell(new Vec3d(0.5, 4.5, 1.1), new Vec3d(0.5, 4.5, 1.6), wall::equals));
        assertFalse(WeaponBlocks.crossesBlockedCell(from, from, wall::equals));
    }

    private static boolean touches(double x, double y, double z, boolean small, boolean giant) {
        return GunHitbox.touches(new Vec3d(x, y, z), BODY, small, giant);
    }
}
