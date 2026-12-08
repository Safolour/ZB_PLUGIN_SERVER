package zb.pl.weapon;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ParticleAudience;

/** Frame and particle data for the charge, ray and healing ring of Resonance. */
public final class ResonanceEffects {
    private static final Sequence ART = load();
    private static final DustColorTransitionParticleEffect RAY = new DustColorTransitionParticleEffect(0x0000ff, 0x00ffff, 2);
    private static final DustColorTransitionParticleEffect RING = new DustColorTransitionParticleEffect(0x0000ff, 63_487, 1);

    private ResonanceEffects() {}

    public static void windup(ParticleAudience particles, ServerWorld world, Vec3d at, int age) {
        if (age < ART.windup().length) emit(particles, world, RAY, at, ART.windup()[age], 1);
    }

    public static void ray(ParticleAudience particles, ServerWorld world, Vec3d at) {
        particles.weapon(world, RAY, true, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    public static void healing(ParticleAudience particles, ServerWorld world, Vec3d at) { emit(particles, world, RING, at, ART.ring(), 0); }

    private static void emit(ParticleAudience particles, ServerWorld world, DustColorTransitionParticleEffect effect, Vec3d at, double[][] points, int count) {
        for (var point : points) {
            particles.weapon(world, effect, true, false, at.x + point[0], at.y + point[1], at.z + point[2], count, 0, 0, 0, 0);
        }
    }

    private static Sequence load() {
        var in = Objects.requireNonNull(ResonanceEffects.class.getResourceAsStream("/zb_pl/resonance_effects.json"));
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Sequence.class);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Invalid resonance particle frames", failure);
        }
    }

    private record Sequence(double[][][] windup, double[][] ring) {}
}
