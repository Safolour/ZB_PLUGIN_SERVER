package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ParticleAudience;

/** Authored multibeam offsets, audio and per-beam particle patterns for copper weapons. */
public final class CopperShotEffects {
    private static final Map<String, Pattern> PATTERNS = load();

    private CopperShotEffects() {}

    public static List<Vec3d> directions(ServerPlayerEntity player, Gun gun) {
        var result = new ArrayList<Vec3d>();
        var forward = player.getRotationVec(1);
        var left = Vec3d.fromPolar(0, player.getYaw() - 90);
        var up = forward.crossProduct(left);
        for (var offset : PATTERNS.get(gun.id()).directions()) {
            result.add(forward.add(left.multiply(offset[0])).add(up.multiply(offset[1])).normalize());
        }
        return result;
    }

    public static void sound(ServerPlayerEntity player, Gun gun) {
        var at = player.getPos();
        for (var cue : PATTERNS.get(gun.id()).sounds()) {
            var event = Registries.SOUND_EVENT.get(Identifier.ofVanilla(cue.id()));
            player.getWorld().playSound(null, at.x, at.y, at.z, event, SoundCategory.PLAYERS, cue.volume(), cue.pitch());
        }
    }

    public static void afterFire(ServerPlayerEntity player, Gun gun) {
        if (gun != Gun.OXIDIZED_COPPER_GUN) return;
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
    }

    public static void trail(ParticleAudience particles, ServerWorld world, Gun gun, int beam, Vec3d from, Vec3d to, Vec3d direction, double travelled) {
        var pattern = PATTERNS.get(gun.id());
        double last = Math.min(travelled + from.distanceTo(to), gun.range() - 1e-6);
        for (int distance = Math.max(1, (int) Math.ceil(travelled - 1e-6)); distance <= last; distance++) {
            var at = from.add(direction.multiply(distance - travelled));
            int halfSteps = distance * 2;
            for (var cue : pattern.cues()) {
                if (cue.beam() != -1 && (cue.beam() != beam || cue.step() != halfSteps)) continue;
                var effect = cue.particle();
                double spread = cue.spread();
                particles.weapon(world, effect, true, false, at.x, at.y, at.z, cue.count(), spread, spread, spread, cue.speed());
            }
        }
    }

    private record Pattern(String id, double[][] directions, SoundCue[] sounds, TrailCue[] cues) {}
    private record SoundCue(String id, float volume, float pitch) {}
    private record TrailCue(int beam, int step, String effect, String block, double spread, double speed, int count) {
        ParticleEffect particle() {
            return switch (effect) {
                case "block" -> new BlockStateParticleEffect(ParticleTypes.BLOCK, Registries.BLOCK.get(Identifier.ofVanilla(block)).getDefaultState());
                case "crit" -> ParticleTypes.CRIT;
                case "scrape" -> ParticleTypes.SCRAPE;
                case "wax_on" -> ParticleTypes.WAX_ON;
                case "large_smoke" -> ParticleTypes.LARGE_SMOKE;
                default -> throw new IllegalArgumentException("Unknown copper particle " + effect);
            };
        }
    }

    private static Map<String, Pattern> load() {
        var in = Objects.requireNonNull(CopperShotEffects.class.getResourceAsStream("/zb_pl/copper_shots.json"));
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return Arrays.stream(new Gson().fromJson(reader, Pattern[].class))
                    .collect(Collectors.toUnmodifiableMap(Pattern::id, Function.identity()));
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Invalid copper gun effects", failure);
        }
    }
}
