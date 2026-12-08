package zb.pl.mob.boss;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/** Last published left-arm position of one model, including authored frames that hold the previous locator. */
final class LamdaArm {
    private static final String RESOURCE = "/zb_pl/lamda_left_arm.json";
    private static final Clip[] CLIPS = load();
    private static final Locator INITIAL = new Locator(-1.3125, 0.8125, -1.607348923880901e-16f, 0, 0);

    private final int[] nextFrames = new int[CLIPS.length];
    private LamdaPose root;
    private Locator published = INITIAL;

    LamdaArm(LamdaPose root) {
        this.root = root;
        Arrays.fill(nextFrames, -1);
    }

    void move(LamdaPose root) { this.root = root; }

    LamdaPose fist() { return published.at(root); }

    void play(String name) {
        if (name.equals("death")) Arrays.fill(nextFrames, -1);
        for (int index = 0; index < CLIPS.length; index++) {
            if (!CLIPS[index].name().equals(name)) continue;
            nextFrames[index] = 0;
            return;
        }
        throw new IllegalArgumentException("Unknown Lamda left-arm clip: " + name);
    }

    void advance() {
        for (int index = 0; index < CLIPS.length; index++) {
            int frame = nextFrames[index];
            if (frame < 0) continue;
            Locator[] clip = CLIPS[index].frames();
            Locator key = clip[frame];
            if (key != null) published = key;
            nextFrames[index] = frame + 1 < clip.length ? frame + 1 : -1;
        }
    }

    private static Clip[] load() {
        try (var stream = Objects.requireNonNull(LamdaArm.class.getResourceAsStream(RESOURCE), RESOURCE);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Clip[].class);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read Lamda's left-arm frames", error);
        }
    }

    private record Clip(String name, Locator[] frames) {}

    private record Locator(double x, double y, double z, double yaw, double pitch) {
        LamdaPose at(LamdaPose root) {
            return new LamdaPose(root.offset(x, y, z), (float) (root.yaw() + yaw), (float) (root.pitch() + pitch));
        }
    }
}
