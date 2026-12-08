package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ParticleAudience;

/** The six authored explosion frames outlive the projectile that emitted them. */
public final class RainbowBurst {
    private static final Palette ART = load();
    private final List<Burst> bursts = new ArrayList<>();
    private final ParticleAudience particles;

    public RainbowBurst(ParticleAudience particles) { this.particles = Objects.requireNonNull(particles); }

    public void start(ServerWorld world, Vec3d at, int color) {
        var effect = new DustColorTransitionParticleEffect(ART.colors()[color], ART.colors()[(color + 1) % ART.colors().length], 1.5f);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 2, 1);
        bursts.add(new Burst(world, at, effect));
    }

    public void tick() { bursts.removeIf(Burst::tick); }
    public void clear() { bursts.clear(); }

    private static Palette load() {
        var in = Objects.requireNonNull(RainbowBurst.class.getResourceAsStream("/zb_pl/rainbow_burst.json"));
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Palette.class);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Invalid rainbow rocket frames", failure);
        }
    }

    private record Palette(int[] colors, double[][][] frames) {}

    private final class Burst {
        private final ServerWorld world;
        private final Vec3d center;
        private final DustColorTransitionParticleEffect effect;
        private int frame;

        Burst(ServerWorld world, Vec3d center, DustColorTransitionParticleEffect effect) {
            this.world = world;
            this.center = center;
            this.effect = effect;
        }

        boolean tick() {
            for (var offset : ART.frames()[frame++]) {
                particles.weapon(world, effect, true, false, center.x + offset[0], center.y + offset[1],
                        center.z + offset[2], 0, 0, 0, 0, 0);
            }
            return frame == ART.frames().length;
        }
    }
}
