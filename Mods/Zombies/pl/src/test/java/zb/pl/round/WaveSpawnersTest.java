package zb.pl.round;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import zb.pl.map.PortalStage;

final class WaveSpawnersTest {
    @Test void searchesWithinThirtyTwoBlocksAndResetsOnlyTheExhaustedScope() {
        var spawners = new WaveSpawners(new Random(1));
        var left = new Vec3d(32, 0, 0);
        var right = new Vec3d(120, 0, 0);
        var otherRight = new Vec3d(125, 0, 0);
        spawners.add("laser", List.of(left, right, otherRight));
        var rightPlayer = List.of(new Vec3d(122, 0, 0));
        var firstRight = spawners.choose("laser", rightPlayer);
        var leftPlayer = List.of(Vec3d.ZERO);
        assertEquals(left, spawners.choose("laser", leftPlayer).position);
        assertEquals(left, spawners.choose("laser", leftPlayer).position);
        assertNotSame(firstRight, spawners.choose("laser", rightPlayer));
    }

    @Test void duplicatedPortalLocationsRemainTwoSlots() {
        var spawners = new WaveSpawners(new Random(2));
        var portal = new Vec3d(300.5, 100, 127.5);
        spawners.add("portal", List.of(portal, portal));
        var active = List.of(portal);
        var first = spawners.choose("window_and_portal", active);
        var second = spawners.choose("window_and_portal", active);
        assertNotSame(first, second);
        assertEquals(first.position, second.position);
        var recycled = spawners.choose("portal", active);
        assertTrue(recycled == first || recycled == second);
    }

    @Test void giantsUseEachCoordinateOncePerWaveEvenWithDuplicateMarkers() {
        var spawners = new WaveSpawners(new Random(3));
        var near = new Vec3d(1, 0, 0);
        var far = new Vec3d(100, 0, 0);
        spawners.add("giant", List.of(near, near, far));
        var active = List.of(Vec3d.ZERO);
        assertEquals(near, spawners.chooseGiant(active).position);
        assertEquals(far, spawners.chooseGiant(active).position);
        assertNull(spawners.chooseGiant(active));
        spawners.startWave();
        assertEquals(near, spawners.chooseGiant(active).position);
    }

    @Test void anchorsUseTheOriginalBlockCentersAndFallbackKeepsTheRequestedType() {
        var spawners = new WaveSpawners(new Random(4));
        var points = PortalStage.laserPoints();
        assertEquals(39, new HashSet<>(points).size());
        assertTrue(points.contains(new Vec3d(294.5, 106, 161.5)));
        var farAway = List.of(new Vec3d(400, 190, 250));
        var anchor = new Vec3d(299.5, 101, 131.5);
        spawners.add("laser", List.of(anchor));
        var first = spawners.choose("laser", farAway);
        assertEquals(anchor, first.position);
        assertTrue(first.exact());
        assertSame(first, spawners.choose("laser", farAway));
        assertNull(spawners.choose("window", farAway));
    }
}
