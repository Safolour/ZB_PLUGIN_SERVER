package zb.pl.presentation.animation;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Matrix4f;

/** Data exported from an authored rig, with unchanged matrix values and tick indices. */
public final class AnimationClips {
    private final Map<String, List<Map<String, AffineTransformation>>> clips;

    private AnimationClips(Map<String, List<Map<String, AffineTransformation>>> clips) { this.clips = clips; }

    public static AnimationClips load(String resource) {
        try (var stream = Objects.requireNonNull(AnimationClips.class.getResourceAsStream(resource), resource);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            Map<String, List<Map<String, float[]>>> source = new Gson().fromJson(reader,
                    new TypeToken<Map<String, List<Map<String, float[]>>>>() {}.getType());
            Map<String, List<Map<String, AffineTransformation>>> result = new HashMap<>();
            source.forEach((clip, frames) -> result.put(clip, frames.stream().map(AnimationClips::pose).toList()));
            return new AnimationClips(Map.copyOf(result));
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read animation " + resource, error);
        }
    }

    public List<Map<String, AffineTransformation>> clip(String name) {
        return Objects.requireNonNull(clips.get(name), name);
    }

    private static Map<String, AffineTransformation> pose(Map<String, float[]> input) {
        Map<String, AffineTransformation> transforms = new HashMap<>();
        input.forEach((bone, matrix) -> transforms.put(bone, new AffineTransformation(new Matrix4f().set(matrix).transpose())));
        return Map.copyOf(transforms);
    }
}
