package zb.pl.mob;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ObjIntConsumer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayTransform;
import zb.pl.weapon.WeaponBlocks;

/** Shared Nether block models and the ordinary blaze fireball. */
final class NetherProjectiles {
    static final String TAG = "zb.pl.nether_projectile";
    private final ServerWorld world;
    private final Set<Entity> displays = new HashSet<>();

    private final ObjIntConsumer<ServerPlayerEntity> blazeDamage;
    private final List<BlazeFireball> blazeFireballs = new ArrayList<>();

    NetherProjectiles(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> blazeDamage) {
        this.world = world;
        this.blazeDamage = blazeDamage;
    }

    void blazeFireball(Vec3d origin, Vec3d target, int damage) {
        var step = BlazeFlight.toward(origin, target).multiply(0.5);
        blazeFireballs.add(new BlazeFireball(origin, step, display(Blocks.FIRE, origin, 0.5f, 0.8f, 0.5f), damage));
    }

    BlockDisplayEntity display(Block block, Vec3d at, float x, float y, float z) {
        var entity = EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND);
        if (entity == null) throw new IllegalStateException("Cannot create PL projectile model");
        entity.setPosition(at);
        ((DisplayBlock) entity).zb$state(block.getDefaultState());
        var transform = (DisplayTransform) entity;
        transform.zb$brightness(new Brightness(15, 0));
        transform.zb$transform(new AffineTransformation(new Vector3f(-x / 2, 0, -z / 2), null, new Vector3f(x, y, z), null));
        entity.addCommandTag(TAG);
        displays.add(entity);
        world.spawnEntity(entity);
        return entity;
    }

    void tick(List<ServerPlayerEntity> players) {
        blazeFireballs.removeIf(fireball -> fireball.tick(players));
    }

    boolean owns(Entity entity) { return displays.contains(entity); }

    void remove(Entity entity) {
        if (entity == null) return;
        displays.remove(entity);
        entity.discard();
    }

    void clear() {
        displays.forEach(Entity::discard);
        displays.clear();
        blazeFireballs.clear();
    }

    private final class BlazeFireball {
        private final Vec3d step;
        private final BlockDisplayEntity model;
        private final int damage;
        private Vec3d position;
        private int age;

        BlazeFireball(Vec3d position, Vec3d step, BlockDisplayEntity model, int damage) {
            this.position = position;
            this.step = step;
            this.model = model;
            this.damage = damage;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            var at = position;
            position = at.add(step);
            model.setPosition(at);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 0.3, 0), 1, -1, 0);
            if (++age % 10 == 0) PlParticles.otherLevels(world, ParticleTypes.FLAME, at.add(0, 0.1, 0), 10, -1, 0.05);
            var contacts = active.stream().filter(player -> player.squaredDistanceTo(at) <= 4).toList();
            if (age < 100 && contacts.isEmpty() && WeaponBlocks.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) return false;
            remove(model);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 20, -1, 0.1);
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.RECORDS, 1, 1);
            contacts.stream().filter(BlazeFlight::adventuring).forEach(player -> blazeDamage.accept(player, damage));
            return true;
        }
    }
}
