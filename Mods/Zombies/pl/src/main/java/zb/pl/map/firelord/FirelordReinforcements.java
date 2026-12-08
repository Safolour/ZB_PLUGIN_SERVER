package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** Lands the authored reinforcement trajectories onto unobstructed, distinct floor positions. */
final class FirelordReinforcements {
    enum Pace {
        ORIGINAL(2), LEGION(3);

        final int halfFramesPerTick;

        Pace(int halfFramesPerTick) { this.halfFramesPerTick = halfFramesPerTick; }
    }

    enum Trail {
        ASH(rgb(1, 0, 0), rgb(1, 0.98f, 0), ParticleTypes.FLAME),
        SMOKE(rgb(0.7804f, 0.1569f, 0.0039f), rgb(1, 0.6471f, 0.1294f), ParticleTypes.LARGE_SMOKE),
        ARCHER(rgb(0, 0.7333f, 1), rgb(0.2549f, 1, 1), ParticleTypes.SOUL_FIRE_FLAME),
        FOLLOWER(rgb(0, 0.5569f, 0.7569f), rgb(0.4f, 0.7608f, 1), ParticleTypes.SCULK_SOUL),
        COMMANDER(rgb(0.6196f, 0.9608f, 1), rgb(0.1373f, 0.5373f, 0.7843f), ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);

        final DustColorTransitionParticleEffect color;
        final List<ParticleEffect> particles;

        Trail(int from, int to, ParticleEffect... particles) {
            this.color = new DustColorTransitionParticleEffect(from, to, 1.5f);
            this.particles = List.of(particles);
        }

        private static int rgb(float red, float green, float blue) {
            return ColorHelper.fromFloats(1, red, green, blue);
        }
    }
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final List<Arrival> arrivals = new ArrayList<>();
    private final Pace pace;
    private int halfFrames;

    FirelordReinforcements(ServerWorld world, FirelordVisuals visuals, Pace pace) {
        this.world = world;
        this.visuals = visuals;
        this.pace = pace;
    }

    void begin(int count, Trail trail, Predicate<Vec3d> allowed) {
        clear();
        var candidates = new ArrayList<double[][][]>();
        for (var entry : FirelordVisuals.CLIPS.summonArcs()) {
            var at = FirelordVisuals.vector(entry[0][0]);
            var block = BlockPos.ofFloored(at);
            if (!world.isChunkLoaded(block) || world.isAir(block.down()) || !world.isAir(block)
                    || !world.isAir(block.up()) || !allowed.test(at)) continue;
            candidates.add(entry);
        }
        for (int index = 0; index < count && !candidates.isEmpty(); index++) {
            var entry = candidates.remove(world.getRandom().nextInt(candidates.size()));
            var arc = entry[world.getRandom().nextBetween(1, entry.length - 1)];
            arrivals.add(new Arrival(index, FirelordVisuals.vector(entry[0][0]), arc, trail));
        }
    }

    boolean pending() { return !arrivals.isEmpty(); }

    void tick(BiConsumer<Integer, Vec3d> land) {
        if (arrivals.isEmpty()) return;
        int firstFrame = halfFrames / 2;
        halfFrames += pace.halfFramesPerTick;
        for (int frame = firstFrame; frame < halfFrames / 2 && pending(); frame++) drawFrame(frame, land);
    }

    private void drawFrame(int frame, BiConsumer<Integer, Vec3d> land) {
        for (var arrival : arrivals) drawTrail(arrival.trail(), FirelordVisuals.vector(arrival.arc()[frame]));
        arrivals.removeIf(arrival -> {
            if (frame + 1 != arrival.arc().length) return false;
            land.accept(arrival.index(), arrival.destination());
            return true;
        });
    }

    void landingCue(Vec3d at) {
        var center = at.add(0, 1, 0);
        particle(ParticleTypes.FLASH, center);
        particle(ParticleTypes.EXPLOSION, center);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, center, 1.5f, 1);
    }

    void ashLandingCue(Vec3d at, Trail trail) {
        var center = at.add(0, 1, 0);
        particle(ParticleTypes.FLASH, center);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, center, 1.5f, 1);
        particle(ParticleTypes.EXPLOSION, center);
        if (trail == Trail.SMOKE) drawTrail(trail, at.add(0, 0.6, 0));
    }

    private void drawTrail(Trail trail, Vec3d at) {
        particle(trail.color, at);
        trail.particles.forEach(kind -> particle(kind, at));
    }

    private void particle(ParticleEffect effect, Vec3d at) {
        PlParticles.otherLevels(world, effect, at, 1, visuals.fewerChance(1), 0);
    }

    void clear() {
        halfFrames = 0;
        arrivals.clear();
    }

    private record Arrival(int index, Vec3d destination, double[][] arc, Trail trail) {}
}
