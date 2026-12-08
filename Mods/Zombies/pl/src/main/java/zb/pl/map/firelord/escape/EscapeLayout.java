package zb.pl.map.firelord.escape;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;

/** Data extracted from the twelve doors, terminal spawn list and all authored chase paths. */
record EscapeLayout(Map<String, Gate> gates, Map<Integer, Node> route, List<Console> consoles,
                    Map<String, int[]> thresholds, Map<String, int[]> broken, Hazards hazards) {
    static final EscapeLayout PL = load();

    private static EscapeLayout load() {
        try (var input = Objects.requireNonNull(EscapeLayout.class.getResourceAsStream("/zb_pl/firelord_escape.json"));
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, EscapeLayout.class);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read PL escape layout", error);
        }
    }

    static Vec3d vector(double[] entry) { return new Vec3d(entry[0], entry[1], entry[2]); }
    static BlockPos block(int[] entry) { return new BlockPos(entry[0], entry[1], entry[2]); }

    record Hazards(List<int[]> floors, List<double[]> rays, List<Shooter> shooters, List<Column> lava,
                   double[][][] fans, float[][][] rayPoses) {}

    record Shooter(double[] position, int yaw, String facing, boolean tall) {}

    record Column(double[] model, float offset, float height, double[] damage, int[] lift) {
        Box volume() { return new Box(damage[0], damage[1], damage[2], damage[3], damage[4], damage[5]); }
    }

    record Gate(int[] closed, int[] open, int[] size, int[] destination, int[] collision) {
        BlockPos source(boolean opening) { return block(opening ? open : closed); }
        BlockPos target() { return block(destination); }
        Vec3i dimensions() { return new Vec3i(size[0], size[1], size[2]); }

        boolean touches(Vec3d at) {
            int x = (int) Math.floor(at.x * 100);
            int y = (int) Math.floor(at.y * 100);
            int z = (int) Math.floor(at.z * 100);
            return between(x, 0) && between(y, 2) && between(z, 4);
        }

        private boolean between(int coordinate, int index) {
            return coordinate >= collision[index] && coordinate <= collision[index + 1];
        }
    }

    record Node(double[] position, double tolerance, int next) {
        Vec3d point() { return vector(position); }
    }

    record Console(String id, double[] where, boolean lever, String group, String branch, double[] title, double[] subtitle) {
        Vec3d position() { return vector(where); }
    }
}
