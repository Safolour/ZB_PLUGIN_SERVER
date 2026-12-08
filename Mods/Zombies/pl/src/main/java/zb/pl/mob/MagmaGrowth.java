package zb.pl.mob;

import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** The ordinary magma cube grows in visible scale steps before each native size change. */
final class MagmaGrowth {
    private static final int MAX_GROWTH = 10;
    private static final int[] LAVA = {20, 40, 60, 90, 130};
    private static final DustColorTransitionParticleEffect EMBERS = new DustColorTransitionParticleEffect(0xff990000, 0xffffcc00, 1);
    private final ServerWorld world;
    private final SlimeEntity body;
    private int timer;
    private int size;
    private int animation;

    MagmaGrowth(ServerWorld world, SlimeEntity body) {
        this.world = world;
        this.body = body;
    }

    int tick() {
        if (animation > 0) grow();
        if (++timer <= 80 && world.getRandom().nextInt(11) == 0) timer += 5;
        if (timer <= 120) return 0;
        timer = 0;
        var before = body.getPos();
        constrainToArena();
        if (size < MAX_GROWTH) ++size;
        if (size == MAX_GROWTH) return 0;
        animation = 1;
        squish(before);
        return 450;
    }

    private void grow() {
        var scale = body.getAttributeInstance(EntityAttributes.SCALE);
        if (animation % 5 == 1) scale.setBaseValue((float) ((20 * size + animation) * 0.05));
        if (animation == 1) NetherAppearance.resizeMagma(body, 1);
        if (++animation <= 20) return;
        animation = 0;
        scale.setBaseValue(1);
        NetherAppearance.resizeMagma(body, size + 1);
        squish(body.getPos());
    }

    private void constrainToArena() {
        var at = body.getPos();
        double x = clampBlock(at.x, 288, 312);
        double y = clampBlock(at.y, 92, 107);
        double z = clampBlock(at.z, 130, 172);
        if (x != at.x || y != at.y || z != at.z) body.setPosition(x, y, z);
    }

    private static double clampBlock(double coordinate, int min, int max) {
        int block = MathHelper.floor(coordinate);
        return block < min ? min : block > max ? max : coordinate;
    }

    private void squish(Vec3d at) {
        ArenaSound.at(world, at, SoundEvents.ENTITY_MAGMA_CUBE_SQUISH, SoundCategory.RECORDS, 1, 1);
    }

    void death() {
        var at = body.getPos();
        for (int pitch : new int[]{1, 1, 0}) {
            ArenaSound.at(world, at, SoundEvents.ENTITY_MAGMA_CUBE_DEATH, SoundCategory.RECORDS, 1, pitch);
        }
        int level = Math.min(size / 2, LAVA.length - 1);
        double spread = (level + 1) * 0.5;
        PlParticles.otherLevels(world, ParticleTypes.DRIPPING_LAVA, at, LAVA[level], -1, spread, spread, spread, 0);
        PlParticles.otherLevels(world, EMBERS, at, LAVA[level] * 2, -1, spread, spread, spread, 0);
    }
}
