package zb.pl.weapon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.FallingVisualBlock;
import zb.pl.presentation.ParticleAudience;

/** The wand and gravity bullets share the old pull, rotating ring and flying fragments. */
public final class GravityVortices {
    private static final String ANCHORED = "cantgyro";
    private static final String FRAGMENT_TAG = "zb.pl.vortex_fragment";
    private final GunModule guns;
    private final ParticleAudience particles;
    private final BooleanSupplier ambientFragments;
    private final List<Vortex> vortices = new ArrayList<>();
    private final List<Fragment> fragments = new ArrayList<>();
    private final Set<Entity> owned = new HashSet<>();

    public GravityVortices(GunModule guns, BooleanSupplier ambientFragments) {
        this.guns = guns;
        this.particles = guns.particles();
        this.ambientFragments = ambientFragments;
    }

    public static void anchor(Entity entity, boolean anchored) {
        if (anchored) entity.addCommandTag(ANCHORED);
        else entity.removeCommandTag(ANCHORED);
    }

    public void forWand(ServerWorld world, Vec3d at) { vortices.add(new Vortex(world, at, false)); }

    public void forBullet(ServerWorld world, Vec3d at) { vortices.add(new Vortex(world, at, true)); }

    public void tick() {
        fragments.removeIf(fragment -> {
            if (!fragment.carrier().isRemoved()) return false;
            owned.remove(fragment.carrier());
            if (fragment.display() != null) {
                owned.remove(fragment.display());
                fragment.display().discard();
            }
            return true;
        });
        vortices.removeIf(Vortex::tick);
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(FRAGMENT_TAG) && !owned.contains(entity)) entity.discard();
    }

    public void clear() {
        owned.forEach(Entity::discard);
        owned.clear();
        fragments.clear();
        vortices.clear();
    }

    private final class Vortex {
        final ServerWorld world;
        final Vec3d at;
        final boolean bullet;
        int age;

        Vortex(ServerWorld world, Vec3d at, boolean bullet) {
            this.world = world;
            this.at = at;
            this.bullet = bullet;
        }

        boolean tick() {
            age++;
            int remaining = (bullet ? 20 : 60) - age;
            double radius = remaining * (bullet ? 0.15 : 0.167);
            if (bullet || remaining > 2) pull(bullet ? 3 : radius);
            if (remaining > (bullet ? 0 : 2)) showRing(radius, (bullet ? 0.1 : 0.334));
            if ((age & 1) == 1 && remaining >= 0) playCue();
            return remaining <= 0;
        }

        private void pull(double radius) {
            double minimum = bullet ? 0.5 : 0.25;
            double step = bullet ? 0.25 : 0.5;
            for (var target : guns.targets(world, at, radius)) {
                if (!(target instanceof MobEntity) || target.getCommandTags().contains(ANCHORED)
                        || target.squaredDistanceTo(at) < minimum * minimum) continue;
                var direction = at.subtract(target.getPos()).normalize();
                var candidate = target.getPos().add(direction.multiply(step + 1));
                if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(candidate)))) continue;
                target.setPosition(target.getPos().add(direction.multiply(step)));
            }
        }

        private void playCue() {
            int pitchStep = bullet ? (age - 1) / 2 : (age - 1) / 6;
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT,
                    SoundCategory.RECORDS, 2, 0.5f + pitchStep / 10f);
        }

        private void showRing(double radius, double inset) {
            for (int point = 1; point <= 16; point++) {
                var direction = Vec3d.fromPolar(0, age * (bullet ? 15 : 5) + point * 360f / 17);
                var pos = at.add(direction.multiply(radius)).add(0, 0.25, 0);
                if (!bullet) {
                    particles.weapon(world, ParticleTypes.WITCH, false, false, pos.x, pos.y, pos.z, 0, 0, 0, 0, 0);
                } else if (ambientFragments.getAsBoolean()) {
                    particles.other(world, ParticleTypes.WITCH, false, false, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
                } else {
                    world.spawnParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z, 0, 0, 0, 0, 0);
                }
                int roll = world.getRandom().nextBetween(1, 100);
                if (roll < 70) continue;
                Block block = roll < 80 ? Blocks.BLUE_TERRACOTTA : roll < 90 ? Blocks.PURPLE_STAINED_GLASS : Blocks.OBSIDIAN;
                var fragmentAt = at.add(direction.multiply(radius - inset)).add(0, -0.75, 0);
                addFragment(world, at, fragmentAt, block, bullet);
            }
        }
    }

    private void addFragment(ServerWorld world, Vec3d at, Vec3d liftedFrom, Block block, boolean miniature) {
        var carrierState = miniature ? Blocks.BARRIER.getDefaultState() : block.getDefaultState();
        var carrier = FallingVisualBlock.zb$create(world, liftedFrom.x, liftedFrom.y, liftedFrom.z, carrierState);
        carrier.timeFalling = 585;
        carrier.dropItem = false;
        carrier.setDestroyedOnLanding();
        var direction = at.subtract(liftedFrom).normalize();
        carrier.setVelocity(direction.x * 0.5, 0.25, direction.z * 0.5);
        add(world, carrier);
        BlockDisplayEntity display = null;
        if (miniature) {
            display = EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND);
            if (display != null) {
                display.setPosition(liftedFrom);
                ((DisplayBlock) display).zb$state(block.getDefaultState());
                var transform = new AffineTransformation(new Vector3f(-0.15f, 0, -0.15f), null, new Vector3f(0.3f), null);
                ((DisplayTransform) display).zb$transform(transform);
                add(world, display);
                display.startRiding(carrier, true);
            }
        }
        fragments.add(new Fragment(carrier, display));
    }

    private void add(ServerWorld world, Entity entity) {
        entity.addCommandTag(FRAGMENT_TAG);
        owned.add(entity);
        world.spawnEntity(entity);
    }

    private record Fragment(FallingBlockEntity carrier, BlockDisplayEntity display) {}
}
