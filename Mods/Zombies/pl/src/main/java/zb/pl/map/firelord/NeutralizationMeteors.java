package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** P2/P4 sweeping grids and P3 tracking marks share the same impact and shield trace. */
final class NeutralizationMeteors {
    private static final Text IMPACT = FirelordEncounter.ability("meteor");
    private static final Identifier SHADOW = Identifier.of("custom", "shadow");
    private static final int DAMAGE = 240;
    private static final DustColorTransitionParticleEffect EMBERS = new DustColorTransitionParticleEffect(
            ColorHelper.fromFloats(1, 0.94f, 0.06f, 0), ColorHelper.fromFloats(1, 1, 0.86f, 0.42f), 1.5f);
    private static final float[][] SPIN = {
            {0, 1}, {0.270598f, 0.923880f}, {0.5f, 0.707107f}, {0.653281f, 0.382683f},
            {0.707107f, 0}, {0.653281f, -0.382683f}, {0.5f, -0.707107f}, {0.270598f, -0.923880f}
    };
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordShelter shelter;
    private final SkillDamage.Sink damage;
    private final List<Meteor> storms = new ArrayList<>();
    private final List<OrderedSite> sweep = new ArrayList<>();

    NeutralizationMeteors(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, SkillDamage.Sink damage) {
        this.world = world;
        this.visuals = visuals;
        this.shelter = shelter;
        this.damage = damage;
    }

    void schedule(int waveTick) {
        if (waveTick == 62) beginSweep();
        if (waveTick < 62 || waveTick > 83 || (waveTick - 62) % 3 != 0) return;
        int count = waveTick == 83 ? 2 : 7;
        while (count-- > 0 && !sweep.isEmpty()) {
            var path = sweep.removeFirst().path();
            storms.add(new Meteor(FirelordVisuals.vector(path[0]), FirelordVisuals.vector(path[1]),
                    FirelordVisuals.vector(path[2]), FirelordVisuals.vector(path[3]), false));
        }
    }

    void target(Vec3d at) {
        var mark = new Vec3d(at.x, 92.1, at.z);
        var rock = mark.add(0, 15, 1);
        storms.add(new Meteor(mark, rock, rock, new Vec3d(0, -1.07143, -0.07143), true));
    }

    void tick(List<ServerPlayerEntity> active) {
        storms.forEach(Meteor::tickShadow);
        storms.removeIf(Meteor::tickRocks);
        storms.removeIf(meteor -> meteor.finish(active));
    }

    void clear() {
        storms.forEach(Meteor::clear);
        storms.clear();
        sweep.clear();
    }

    private void beginSweep() {
        sweep.clear();
        var sites = new ArrayList<double[][]>(List.of(FirelordVisuals.CLIPS.meteors()));
        var random = world.getRandom();
        for (int index = 0; index < 51; index++) {
            var path = sites.remove(random.nextInt(sites.size()));
            int rowWeight = (int) ((path[0][2] - 132.5) / 3) * 10_000;
            sweep.add(new OrderedSite(path, rowWeight + random.nextInt(40_000)));
        }
        sweep.sort(Comparator.comparingInt(OrderedSite::weight));
    }

    private record OrderedSite(double[][] path, int weight) {}

    private final class Meteor {
        private final Vec3d at;
        private final List<Vec3d> origins;
        private final Vec3d step;
        private final ItemDisplayEntity shadow;
        private final List<BlockDisplayEntity> rocks = new ArrayList<>(2);
        private final boolean tracking;
        private int tick;

        Meteor(Vec3d at, Vec3d first, Vec3d second, Vec3d step, boolean tracking) {
            this.at = at;
            this.tracking = tracking;
            origins = List.of(first, second);
            this.step = step;
            shadow = visuals.model(at, Items.DIAMOND, SHADOW, ItemDisplayContext.NONE, new Vector3f(), false);
            var display = (DisplayTransform) shadow;
            display.zb$width(0);
            display.zb$height(0);
            visuals.sound(SoundEvents.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, SoundCategory.HOSTILE,
                    tracking ? at.subtract(0, 0.1, 0) : at, 1.5f, 0);
        }

        void tickShadow() {
            ++tick;
            if (tick <= 33) {
                float size = tick * 12 / 100f;
                ((DisplayTransform) shadow).zb$transform(new AffineTransformation(null, null, new Vector3f(size, 0, size), null));
            }
            if (tick == 20) for (var origin : origins) {
                var rock = visuals.block(origin, Blocks.MAGMA_BLOCK.getDefaultState(), pose(0), true);
                ((DisplayTransform) rock).zb$interpolateFor(1);
                rocks.add(rock);
            }
        }

        boolean tickRocks() {
            // Grid rocks start moving on the creation beat. Tracking rocks are picked up on the following beat.
            int rockAge = tick - (tracking ? 20 : 19);
            if (rockAge < 1 || rockAge > 14) return false;
            for (int index = 0; index < rocks.size(); index++) {
                var rock = rocks.get(index);
                var from = rock.getPos();
                var next = from.add(step);
                ((DisplayTransform) rock).zb$transform(pose((rockAge - 1 + index * 4) % 8));
                PlParticles.otherLevels(world, ParticleTypes.SMALL_FLAME, from, 1, visuals.fewerChance(1), 0.05);
                PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, from, 1, visuals.fewerChance(1), 0.03);
                PlParticles.otherLevels(world, EMBERS, from, 1, visuals.fewerChance(1), 0);
                rock.setPosition(next);
                if (traceShelter(from, next)) {
                    clear();
                    return true;
                }
            }
            if (rockAge == 14) clearRocks();
            return false;
        }

        boolean finish(List<ServerPlayerEntity> active) {
            if (tick < 35) return false;
            impact(active);
            clear();
            return true;
        }

        private boolean traceShelter(Vec3d from, Vec3d next) {
            var heading = FirelordProjectiles.fireDirection(from, next, 0, false);
            for (int step = 0; step <= 4; step++) {
                if (shieldCollision(from.add(heading.multiply(step * 0.25)))) return true;
            }
            return shieldCollision(next);
        }

        private boolean shieldCollision(Vec3d position) {
            if (!shelter.intercept(position, DAMAGE)) return false;
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, position, 1, visuals.fewerChance(1), 0);
            return true;
        }

        private AffineTransformation pose(int frame) {
            var angle = SPIN[frame];
            var rotation = new Quaternionf(angle[0], 0, angle[0], angle[1]).normalize();
            return new AffineTransformation(new Vector3f(-0.25f), rotation, new Vector3f(0.5f), null);
        }

        private void impact(List<ServerPlayerEntity> active) {
            var location = tracking ? at : at.add(0, 0.1, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, location, 3, 1, 1);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, location, -1, visuals.fewerChance(1), 1);
            PlParticles.otherLevels(world, ParticleTypes.FLASH, location, 1, visuals.fewerChance(1), 0);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, location, 20, 10, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, location, 20, 10, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, location, 20, 10, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, location, 5, 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, location, -1, visuals.fewerChance(1), 0);
            var explode = SoundEvents.ENTITY_GENERIC_EXPLODE.value();
            visuals.sound(explode, SoundCategory.HOSTILE, location, 1.5f, 1);
            visuals.sound(explode, SoundCategory.HOSTILE, location, 1.5f, 0);
            if (shelter.near(location, 6.6)) shelter.hit(DAMAGE);
            var area = new Box(location.add(-2, -4, -2), location.add(3, 5, 3));
            for (var player : active) {
                if (player.interactionManager.getGameMode() != GameMode.ADVENTURE || !area.intersects(player.getBoundingBox())) continue;
                double dx = player.getX() - location.x;
                double dz = player.getZ() - location.z;
                if (dx * dx + dz * dz <= 4 && !shelter.protects(player.getPos())) damage.hit(player, DAMAGE, IMPACT);
            }
        }

        void clear() {
            visuals.remove(shadow);
            clearRocks();
        }

        private void clearRocks() {
            rocks.forEach(visuals::remove);
            rocks.clear();
        }
    }
}
