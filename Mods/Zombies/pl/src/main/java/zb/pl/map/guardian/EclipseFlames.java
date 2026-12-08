package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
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
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** Soul flames aimed at nearby players when the R30 Eclipse orb launches them. */
final class EclipseFlames {
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Consumer<Entity> spawn, remove;
    private final List<Flame> flying = new ArrayList<>();

    EclipseFlames(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.damage = damage;
        this.spawn = spawn;
        this.remove = remove;
    }

    void launch(Vec3d at, Vec3d target) {
        var aim = GuardianAim.toward(at, target);
        var random = world.getRandom();
        var origin = at.add(aim.offset(random.nextBetween(-5, 5) / 10f, random.nextBetween(-10, 10) / 10f,
                random.nextBetween(-5, 5) / 10f));
        var direction = new GuardianAim(aim.yaw() + random.nextBetween(-30, 30) / 10f,
                Math.clamp(aim.pitch() + random.nextBetween(-30, 30) / 10f, -90, 90));
        var display = Objects.requireNonNull(EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND));
        display.setPosition(at);
        ((DisplayBlock) display).zb$state(Blocks.SOUL_FIRE.getDefaultState());
        var transform = (DisplayTransform) display;
        transform.zb$transform(new AffineTransformation(new Vector3f(-0.25f, 0, -0.25f), null,
                new Vector3f(0.5f, 0.8f, 0.5f), null));
        transform.zb$brightness(new Brightness(15, 0));
        spawn.accept(display);
        flying.add(new Flame(display, origin, direction.offset(0, 0, 0.5)));
    }

    void tick(List<ServerPlayerEntity> active) { flying.removeIf(flame -> flame.tick(active)); }

    void clear() {
        flying.forEach(flame -> remove.accept(flame.display));
        flying.clear();
    }

    private final class Flame {
        private final BlockDisplayEntity display;
        private final Vec3d step;
        private Vec3d position;
        private int age;

        Flame(BlockDisplayEntity display, Vec3d position, Vec3d step) {
            this.display = display;
            this.position = position;
            this.step = step;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            var at = position;
            position = at.add(step);
            display.setPosition(at);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 0.3, 0), 1, -1, 0);
            if (++age % 10 == 0) PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, at.add(0, 0.1, 0), 10, -1, 0.05);
            var hit = active.stream().filter(player -> player.squaredDistanceTo(at) <= 4).toList();
            if (age <= 100 && hit.isEmpty() && GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) return false;
            remove.accept(display);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, at, 20, -1, 0.1);
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.RECORDS, 1, 1);
            hit.forEach(player -> damage.accept(player, 30));
            return true;
        }
    }
}
