package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ParticleAudience;

/** Renders authored hitscan particles at their half-block samples along each span of the shot. */
public final class GunTrails {
    private static final Map<String, Pattern> PATTERNS = load();

    private GunTrails() {}

    /** Resolve the full authored catalog during weapon setup rather than on the first shot. */
    static void validateCatalog() {
        if (PATTERNS.isEmpty()) throw new IllegalStateException("Missing hitscan trails");
    }

    public static void renderSamples(ParticleAudience particles, ServerWorld world, Gun gun, Vec3d from, Vec3d direction, int first, int last, int shotColor) {
        var pattern = PATTERNS.get(gun.id());
        if (pattern == null) return;
        int start = (first + pattern.stride() - 1) / pattern.stride() * pattern.stride();
        int end = Math.min(last, gun.halfBlockRange() - 1);
        for (int step = start; step <= end; step += pattern.stride()) {
            var at = from.add(direction.multiply((step - first) * 0.5));
            int roll = pattern.colors() > 0 ? world.getRandom().nextBetween(1, pattern.colors()) : 0;
            for (var cue : pattern.cues()) {
                if (cue.data().includes(step, roll, shotColor)) cue.send(particles, world, at);
            }
        }
    }

    private static Map<String, Pattern> load() {
        var resource = Objects.requireNonNull(GunTrails.class.getResourceAsStream("/zb_pl/gun_trails.json"));
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return Arrays.stream(new Gson().fromJson(reader, PatternData[].class))
                    .collect(Collectors.toUnmodifiableMap(PatternData::id, PatternData::compile));
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid hitscan trails", failure);
        }
    }

    private record PatternData(String id, int stride, List<CueData> cues) {
        Pattern compile() {
            if (stride < 1 || cues.isEmpty()) throw new IllegalStateException("Invalid hitscan trail for " + id);
            return new Pattern(stride, cues.stream().mapToInt(CueData::roll).max().orElse(0),
                    cues.stream().map(cue -> new Cue(cue, cue.particle(id))).toList());
        }
    }

    private record Pattern(int stride, int colors, List<Cue> cues) {}

    private record CueData(String effect, int color, int toColor, float size, int first, int last,
                           int roll, int shotColor, double spread, double speed, int count, int detail) {
        boolean includes(int step, int selected, int volleyColor) {
            return step >= first && step <= last && (roll == 0 || roll == selected)
                    && (shotColor < 0 || shotColor == volleyColor);
        }

        ParticleEffect particle(String gunId) {
            return switch (effect) {
                case "dust" -> new DustParticleEffect(color, size);
                case "dust_color_transition" -> new DustColorTransitionParticleEffect(color, toColor, size);
                case "tinted_leaves" -> TintedParticleEffect.create(ParticleTypes.TINTED_LEAVES, color);
                default -> {
                    if (Registries.PARTICLE_TYPE.getOptionalValue(Identifier.ofVanilla(effect)).orElse(null) instanceof SimpleParticleType particle) yield particle;
                    throw new IllegalStateException("Invalid hitscan particle " + effect + " for " + gunId);
                }
            };
        }
    }

    private record Cue(CueData data, ParticleEffect particle) {
        void send(ParticleAudience particles, ServerWorld world, Vec3d at) {
            if (data.detail() == 2) {
                double spread = data.spread();
                particles.weapon(world, particle, true, false, at.x, at.y, at.z, data.count(), spread, spread, spread, data.speed());
            } else {
                particles.weaponFixed(world, particle, true, data.detail() == 1, at, data.count(), data.spread(), data.speed());
            }
        }
    }
}
