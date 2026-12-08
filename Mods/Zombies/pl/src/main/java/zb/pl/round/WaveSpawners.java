package zb.pl.round;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.util.math.Vec3d;
import zb.pl.window.ArenaWindows;
import zb.pl.map.PortalStage;

/** Reserves the original marker positions by location type and player distance. */
final class WaveSpawners {
    private static final int RANGE_SQUARED = 32 * 32;
    private final Random random;
    private final List<Point> points = new ArrayList<>();
    private final Set<Point> used = new HashSet<>();
    private final Set<Vec3d> giantsThisWave = new HashSet<>();

    WaveSpawners(Random random) { this.random = random; }

    void start(ArenaWindows windows, PortalStage portal) {
        clear();
        for (var window : windows.windows()) points.add(new Point(window.spawner(), window, "window"));
        add("portal", portal.spawners());
        add("giant", portal.giantPoints());
        add("magma", PortalStage.magmaPoints());
        add("laser", PortalStage.laserPoints());
    }

    void add(String kind, List<Vec3d> positions) {
        for (var position : positions) points.add(new Point(position, null, kind));
    }

    void startWave() { giantsThisWave.clear(); }

    Vec3d dropOrigin() { return randomPoint(points).position; }

    void clear() {
        points.clear();
        used.clear();
        giantsThisWave.clear();
    }

    Point choose(String kind, List<Vec3d> playerPositions) {
        var matching = points.stream().filter(point -> point.matches(kind)).toList();
        if (matching.isEmpty() || playerPositions.isEmpty()) return null;
        var player = playerPositions.get(random.nextInt(playerPositions.size()));
        var scope = nearby(matching, player);
        if (scope.isEmpty()) {
            // Do not drop the spawn if the chosen player is away from all points of this type.
            scope = matching;
        }
        var available = scope.stream().filter(point -> !used.contains(point)).toList();
        if (available.isEmpty()) {
            used.removeAll(scope);
            available = scope;
        }
        var selected = randomPoint(available);
        used.add(selected);
        return selected;
    }

    Point chooseGiant(List<Vec3d> playerPositions) {
        var available = points.stream().filter(point -> point.matches("giant") && !giantsThisWave.contains(point.position)).toList();
        if (available.isEmpty() || playerPositions.isEmpty()) return null;
        var player = playerPositions.get(random.nextInt(playerPositions.size()));
        var nearby = nearby(available, player);
        var selected = randomPoint(nearby.isEmpty() ? available : nearby);
        giantsThisWave.add(selected.position);
        return selected;
    }

    private static List<Point> nearby(List<Point> eligible, Vec3d origin) {
        return eligible.stream().filter(point -> point.position.squaredDistanceTo(origin) <= RANGE_SQUARED).toList();
    }

    private Point randomPoint(List<Point> available) { return available.get(random.nextInt(available.size())); }

    static final class Point {
        final Vec3d position;
        final ArenaWindows.Window window;
        private final String kind;

        Point(Vec3d position, ArenaWindows.Window window, String kind) {
            this.position = position;
            this.window = window;
            this.kind = kind;
        }

        boolean exact() { return "laser".equals(kind); }

        boolean matches(String requested) {
            if (requested.equals("window_and_portal")) return kind.equals("window") || kind.equals("portal");
            return kind.equals(requested);
        }
    }
}
