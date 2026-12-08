package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayTransform;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** The crimson guardian's level missile volleys and their independent collision clock. */
final class CrimsonMissiles {
    private static final List<Integer> FIRST_VOLLEY = List.of(0, 10, -10);
    private static final List<Integer> SECOND_VOLLEY = List.of(5, -5, 15, -15);
    private static final List<Integer> THIRD_VOLLEY = List.of(0, 10, -10, 20, -20);
    private static final int MAX_AGE = 100;
    private static final double SPEED = 0.35;
    private static final DustParticleEffect HIT_DUST = new DustParticleEffect(0xff0000, 1.5f);
    private final ServerWorld world;
    private final Consumer<Entity> spawn, remove;
    private final List<Missile> flying = new ArrayList<>();

    CrimsonMissiles(ServerWorld world, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.spawn = spawn;
        this.remove = remove;
    }

    void start(GuardianEntity guardian) {
        GuardianPulseVisuals.glow(guardian, "zombie.crimsonguardian", Formatting.DARK_RED);
        particle(ParticleTypes.SOUL_FIRE_FLAME, guardian.getPos().add(0, 1, 0), 30, 0, 0.2);
        sound(SoundEvents.ENTITY_WITHER_AMBIENT, guardian.getPos(), 2, 1);
    }

    void cast(GuardianEntity guardian, int phase, int attackTick, int yaw) {
        var angles = offsets(attackTick);
        if (angles.isEmpty()) return;
        Vec3d body = guardian.getPos();
        Vec3d muzzle = body.add(forward(yaw).multiply(0.5));
        particle(ParticleTypes.FLASH, muzzle, 1, 0, 0);
        particle(ParticleTypes.EXPLOSION, muzzle, 3, 0, 2);
        particle(ParticleTypes.END_ROD, muzzle, 5, 0, 0.2);
        particle(ParticleTypes.TRIAL_SPAWNER_DETECTION, muzzle, 5, 0, 0);
        sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), body, 3, 2);
        sound(SoundEvents.ENTITY_WITHER_HURT, body, 3, 2);

        Vec3d origin = launchPoint(body, phase);
        for (int angle : angles) {
            Vec3d target = origin.add(forward(yaw + angle));
            flying.add(new Missile(guardian, origin, facingYaw(target.subtract(origin))));
        }
    }

    void tick(List<ServerPlayerEntity> active) {
        flying.removeIf(missile -> {
            if (!missile.tick(active)) return false;
            remove.accept(missile.display);
            return true;
        });
    }

    void clear() {
        flying.forEach(missile -> remove.accept(missile.display));
        flying.clear();
    }

    static List<Integer> offsets(int attackTick) {
        return switch (attackTick) {
            case 20 -> FIRST_VOLLEY;
            case 40 -> SECOND_VOLLEY;
            case 60 -> THIRD_VOLLEY;
            default -> List.of();
        };
    }

    static int aim(Vec3d origin, Vec3d target) { return MathHelper.floor(facingYaw(target.subtract(origin))); }

    private static float facingYaw(Vec3d direction) {
        return MathHelper.wrapDegrees((float) (MathHelper.atan2(direction.z, direction.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
    }

    private static Vec3d forward(float yaw) {
        float bearing = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(bearing), 0, MathHelper.sin(bearing));
    }

    static Vec3d launchPoint(Vec3d body, int phase) { return body.add(0, phase == 0 ? 1.25 : 0.7, 0); }

    private void hit(GuardianEntity guardian, List<ServerPlayerEntity> targets, Vec3d at) {
        sound(SoundEvents.ENTITY_WITHER_HURT, at, 2, 2);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 2);
        sound(SoundEvents.ENTITY_GENERIC_HURT, at, 2, 0);
        particle(ParticleTypes.FLASH, at, 1, 0, 0);
        particle(HIT_DUST, at.add(0, 1, 0), 20, 0.5, 0);
        for (var player : targets) {
            var above = player.getPos().add(0, 1, 0);
            particle(ParticleTypes.FLASH, above, 1, 0, 0);
            particle(ParticleTypes.EXPLOSION, above, 1, 0, 0);
            particle(ParticleTypes.FLAME, above, 20, 0, 0.1);
            if (guardian.isAlive()) player.damage(world, world.getDamageSources().mobAttack(guardian), 14);
        }
    }

    private void explode(Vec3d at) {
        particle(ParticleTypes.FLASH, at, 1, 0, 0);
        particle(ParticleTypes.EXPLOSION, at, 1, 0, 0);
        particle(ParticleTypes.END_ROD, at, 10, 0, 0.1);
        particle(ParticleTypes.FLAME, at, 10, 0, 0.1);
        sound(SoundEvents.BLOCK_NOTE_BLOCK_GUITAR.value(), at, 2, 0);
        sound(SoundEvents.ENTITY_ENDER_EYE_DEATH, at, 2, 0);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Missile {
        private final GuardianEntity guardian;
        private final BlockDisplayEntity display;
        private final Vec3d step;
        private int age;

        Missile(GuardianEntity guardian, Vec3d origin, float yaw) {
            this.guardian = guardian;
            this.step = forward(yaw).multiply(SPEED);
            this.display = Objects.requireNonNull(EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND));
            display.refreshPositionAndAngles(origin.x, origin.y, origin.z, yaw, 0);
            display.setGlowing(true);
            ((DisplayBlock) display).zb$state(Blocks.CYAN_STAINED_GLASS.getDefaultState());
            var transform = (DisplayTransform) display;
            transform.zb$glow(10354688);
            transform.zb$transform(new AffineTransformation(new Vector3f(-0.25f), null, new Vector3f(0.5f), null));
            spawn.accept(display);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (display.isRemoved()) return true;
            var at = display.getPos();
            display.setPosition(at.add(step));
            ++age;
            // The old function keeps its sampled position after moving the display.
            particle(ParticleTypes.FLAME, at, 1, 0.05, 0.03);
            particle(ParticleTypes.SMOKE, at, 4, 0.05, 0);
            var targets = active.stream().filter(player -> player.squaredDistanceTo(at) <= 0.25).toList();
            boolean hitPlayer = !targets.isEmpty();
            if (hitPlayer) hit(guardian, targets, at);
            boolean hitWall = !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)));
            // A wall adds its burst even on a player hit. Expiry adds a burst only to a surviving missile.
            boolean expired = age >= MAX_AGE;
            if (hitWall || expired && !hitPlayer) explode(at);
            return hitPlayer || hitWall || expired;
        }
    }
}
