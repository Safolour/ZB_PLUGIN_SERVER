package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import zb.pl.presentation.ParticleAudience;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Sound and particle choices shared by the live and reflected spans of a shot. */
public final class GunPresentation {
    private static final Map<String, SoundPattern> AUDIO = loadAudio();
    private static final TintedParticleEffect LAMENT_RING = TintedParticleEffect.create(ParticleTypes.ENTITY_EFFECT, 2_130_771_967);

    private GunPresentation() {}

    public static void report(ServerPlayerEntity player, Gun gun, boolean burst) {
        var pattern = AUDIO.get(gun.id());
        if (pattern == null) return;
        var cues = burst ? pattern.burst() : pattern.primary();
        int options = cues.stream().mapToInt(SoundCue::roll).max().orElse(0);
        int selected = options == 0 ? 0 : player.getRandom().nextBetween(1, options);
        for (var cue : cues) if (cue.roll() == 0 || cue.roll() == selected) cue.play(player);
    }

    private static Map<String, SoundPattern> loadAudio() {
        var resource = Objects.requireNonNull(GunPresentation.class.getResourceAsStream("/zb_pl/gun_sounds.json"));
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return Arrays.stream(new Gson().fromJson(reader, SoundPattern[].class))
                    .collect(Collectors.toUnmodifiableMap(SoundPattern::id, Function.identity()));
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid gun sounds", failure);
        }
    }

    private record SoundPattern(String id, List<SoundCue> primary, List<SoundCue> burst) {}

    private record SoundCue(int roll, String sound, String channel, float volume, float pitch) {
        void play(ServerPlayerEntity player) {
            var event = Registries.SOUND_EVENT.get(Identifier.ofVanilla(sound));
            var category = switch (channel) {
                case "ambient" -> SoundCategory.AMBIENT;
                case "player" -> SoundCategory.PLAYERS;
                case "record" -> SoundCategory.RECORDS;
                default -> throw new IllegalStateException("Invalid gun sound category " + channel);
            };
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), event, category, volume, pitch);
        }
    }

    static void magnumImpact(ParticleAudience particles, ServerWorld world, Vec3d point) {
        particles.weaponFixed(world, ParticleTypes.LAVA, true, true, point, 1, 0, 0.1);
        particles.weaponFixed(world, ParticleTypes.LARGE_SMOKE, true, true, point, 2, 0, 0.3);
    }

    public static void lamentHeal(ParticleAudience particles, ServerPlayerEntity player) {
        var world = player.getWorld();
        var center = player.getPos();
        emit(particles, world, ParticleTypes.HEART, center.add(0, 1, 0), 2, 0.3, 0, true);
        for (int point = 0; point <= 52; point++) {
            double theta = 2 * Math.PI * point / 52;
            double dx = Math.round(-50_000 * Math.sin(theta)) / 10_000.0;
            double dz = Math.round(-50_000 * Math.cos(theta)) / 10_000.0;
            emit(particles, world, LAMENT_RING, center.add(dx, 0, dz), 0, 0, 0, true);
        }
    }

    private static void emit(ParticleAudience particles, ServerWorld world, ParticleEffect effect, Vec3d at, int count, double spread, double speed, boolean close) {
        particles.weaponTrail(world, effect, at.x, at.y, at.z, count, spread, spread, spread, speed, close);
    }
}
