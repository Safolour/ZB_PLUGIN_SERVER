package zb.pl.mob.boss;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** One R10 missile with a fixed aim point and the authored three-phase flight. */
final class GolemMissile {
    private final ServerWorld world;
    private final ItemDisplayEntity display;
    private final Vec3d target;
    private final Consumer<Entity> remove;
    private Pose pose;
    private int ticks;

    GolemMissile(ServerWorld world, Vec3d from, float yaw, float pitch, Vec3d target, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.pose = new Pose(from, yaw, pitch);
        this.target = target;
        this.remove = remove;
        display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) throw new IllegalStateException("Cannot create golem missile display");
        ((DisplayItem) display).zb$item(new ItemStack(Items.SPYGLASS));
        var transform = (DisplayTransform) display;
        transform.zb$transform(new AffineTransformation(null, new Quaternionf().rotationX(1.57f), new Vector3f(1.5f, 1, 1.5f), null));
        transform.zb$glow(0xff0000);
        display.setGlowing(true);
        moveDisplay();
        launch(from);
        spawn.accept(display);
    }

    private void launch(Vec3d from) {
        full(ParticleTypes.LAVA, from, 3, 0, 0);
        full(ParticleTypes.END_ROD, from, 3, 0, 0.1);
        full(ParticleTypes.FLASH, from, 1, 0, 0);
        full(ParticleTypes.EXPLOSION, from, 1, 0, 0);
        full(ParticleTypes.LARGE_SMOKE, from, 5, 0, 0.1);
        full(ParticleTypes.BUBBLE_POP, from, 10, 0.1, 0);
        world.playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.RECORDS, 2, 1);
        for (int i = 0; i < 2; ++i) {
            world.playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.RECORDS, 2, 2);
        }
    }

    boolean tick(LivingEntity owner, List<ServerPlayerEntity> active) {
        ++ticks;
        // The old tick function takes its position and rotation once, before moving the display.
        Pose start = pose;
        Vec3d at = start.position();
        boolean near = ticks <= 12 && active.stream().anyMatch(player -> adventurer(player) && player.squaredDistanceTo(at) <= 25);
        pose = start.advance(ticks, target, near);
        moveDisplay();
        trail(start);
        boolean struck = false;
        for (var player : active) {
            if (!adventurer(player) || player.squaredDistanceTo(at) > 4) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
            full(ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 10, 0.2, 0.2);
            player.damage(world, world.getDamageSources().mobAttack(owner), 8);
            struck = true;
        }
        if (!struck && ticks <= 200 && GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(start.offset(0.75))))) return true;
        finish(start, active);
        return false;
    }

    private void trail(Pose from) {
        full(ParticleTypes.FIREWORK, from.offset(-0.5), 1, 0, 0);
        full(ParticleTypes.FIREWORK, from.offset(-0.25), 1, 0, 0);
        PlParticles.otherLevels(world, ParticleTypes.FIREWORK, from.position(), 1, 1, 0);
        full(ParticleTypes.ELECTRIC_SPARK, from.position(), 1, 0, 0);
        full(ParticleTypes.LARGE_SMOKE, from.position(), 1, 0, 0.1);
    }

    private void finish(Pose from, List<ServerPlayerEntity> active) {
        Vec3d at = from.position();
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
        full(ParticleTypes.FLASH, at, 1, 0, 0);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_END_GATEWAY_SPAWN, SoundCategory.RECORDS, 2, 1);
        Vec3d behind = from.offset(-0.75);
        if (active.stream().anyMatch(player -> player.squaredDistanceTo(behind) <= 6.25)) {
            full(ParticleTypes.ELECTRIC_SPARK, behind.add(0, 1, 0), 10, 0.2, 0.2);
        }
        discard();
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private static boolean adventurer(ServerPlayerEntity player) {
        return player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    void discard() { remove.accept(display); }

    private void moveDisplay() { display.refreshPositionAndAngles(pose.position(), pose.yaw(), pose.pitch()); }

    record Pose(Vec3d position, float yaw, float pitch) {
        Pose advance(int tick, Vec3d target, boolean nearPlayer) {
            if (tick >= 26) return new Pose(offset(0.75), yaw, pitch);
            if (tick <= 12 && !nearPlayer) {
                float climb = tick <= 4 ? 15 : tick <= 9 ? 7.5f : 0;
                return new Pose(offset(0.5), yaw, Math.max(-90, pitch - climb));
            }
            var point = facing(offset(1), target).offset(0.5);
            var toward = facing(position, point);
            var next = toward.offset(0.5);
            return facing(next, point);
        }

        Vec3d offset(double distance) { return position.add(Vec3d.fromPolar(pitch, yaw).multiply(distance)); }

        private static Pose facing(Vec3d from, Vec3d target) {
            var delta = target.subtract(from);
            float nextYaw = MathHelper.wrapDegrees((float) Math.toDegrees(MathHelper.atan2(delta.z, delta.x)) - 90);
            float nextPitch = MathHelper.wrapDegrees((float) -Math.toDegrees(MathHelper.atan2(delta.y, delta.horizontalLength())));
            return new Pose(from, nextYaw, nextPitch);
        }
    }
}
