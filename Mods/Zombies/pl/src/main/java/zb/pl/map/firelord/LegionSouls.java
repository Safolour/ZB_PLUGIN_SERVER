package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.block.Blocks;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** Follower death launches a soul that can become a new opponent when it lands. */
final class LegionSouls {
    private static final DustColorTransitionParticleEffect GLOW = new DustColorTransitionParticleEffect(
            ColorHelper.fromFloats(1, 1, 1, 1), ColorHelper.fromFloats(1, 0, 0.8157f, 1), 1);
    private static final double[][] BURST = {
            {0, -1.00}, {-0.25, -0.97}, {-0.48, -0.88}, {-0.68, -0.73},
            {-0.84, -0.54}, {-0.95, -0.31}, {-1.00, -0.06}, {-0.98, 0.19},
            {-0.90, 0.43}, {-0.77, 0.64}, {-0.59, 0.81}, {-0.37, 0.93},
            {-0.13, 0.99}, {0.13, 0.99}, {0.37, 0.93}, {0.59, 0.81},
            {0.77, 0.64}, {0.90, 0.43}, {0.98, 0.19}, {1.00, -0.06},
            {0.95, -0.31}, {0.84, -0.54}, {0.68, -0.73}, {0.48, -0.88},
            {0.25, -0.97}
    };
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordShelter shelter;
    private final Consumer<Vec3d> landed;
    private final List<Soul> souls = new ArrayList<>();

    LegionSouls(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, Consumer<Vec3d> landed) {
        this.world = world;
        this.visuals = visuals;
        this.shelter = shelter;
        this.landed = landed;
    }

    void queue(Vec3d death) {
        var rng = world.getRandom();
        souls.add(new Soul(death.add(0, 1.5, 0), rng.nextBetween(-220, 220), rng.nextBetween(-220, 220)));
    }

    boolean pending() { return !souls.isEmpty(); }
    void clear() { souls.clear(); }
    void tick() { souls.removeIf(Soul::tick); }

    private void spawn(Vec3d position) {
        var at = new Vec3d(position.x, MathHelper.floor(position.y), position.z);
        if (shelter.protects(at)) return;
        var center = at.add(0, 0.5, 0);
        for (int index = 0; index < BURST.length; index++) {
            var direction = BURST[index];
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, center, 0, index % 2 == 0 ? 0 : -1,
                    direction[0], 0, direction[1], 0.1);
        }
        particle(GLOW, at, 1, 0);
        particle(ParticleTypes.SOUL_FIRE_FLAME, at, 1, 0);
        particle(ParticleTypes.FIREWORK, center, 5, 0.1);
        particle(ParticleTypes.FLASH, center, 1, 0);
        landed.accept(at);
    }

    private void particle(ParticleEffect particle, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, particle, at, count, visuals.fewerChance(count), speed);
    }

    private boolean passable(Vec3d location) {
        var block = world.getBlockState(BlockPos.ofFloored(location));
        return block.isOf(Blocks.AIR) || block.isOf(Blocks.FIRE) || block.isOf(Blocks.SOUL_FIRE);
    }

    private final class Soul {
        private Vec3d position;
        private int motionX, motionY = 430, motionZ;
        private int age;

        private Soul(Vec3d position, int motionX, int motionZ) {
            this.position = position;
            this.motionX = motionX;
            this.motionZ = motionZ;
        }

        private boolean tick() {
            particle(GLOW, position, 1, 0);
            particle(ParticleTypes.SOUL_FIRE_FLAME, position, 1, 0);
            var at = position;
            int x = MathHelper.floor(at.x * 1000);
            var next = new Vec3d((x + motionX) * 0.001, at.y, at.z);
            if (passable(next)) at = next;
            else {
                at = new Vec3d(x * 0.001, at.y, at.z);
                motionX = 0;
            }
            int z = MathHelper.floor(at.z * 1000);
            next = new Vec3d(at.x, at.y, (z + motionZ) * 0.001);
            if (passable(next)) at = next;
            else {
                at = new Vec3d(at.x, at.y, z * 0.001);
                motionZ = 0;
            }
            int y = MathHelper.floor(at.y * 1000);
            next = new Vec3d(at.x, (y + motionY) * 0.001, at.z);
            if (passable(next)) position = next;
            else if (motionY <= 0) {
                spawn(next.add(0, 1, 0));
                return true;
            } else {
                position = new Vec3d(at.x, y * 0.001, at.z);
                motionY = 0;
            }
            motionY -= 46;
            if (++age < 60) return false;
            spawn(position);
            return true;
        }
    }
}
