package zb.pl.mob.boss;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import java.util.stream.IntStream;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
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
import zb.pl.presentation.ArenaSound;
import zb.pl.weapon.WeaponBlocks;

/** Runs the room's fired missiles, expanding landing shocks, and sprint effects. */
public final class LamdaOrdnance {
    private static final DustParticleEffect WARNING = new DustParticleEffect(0xffff0000, 1);
    private static final List<Vec3d> SPRINT_STOP_DIRECTIONS = IntStream.rangeClosed(0, 37).mapToObj(index -> {
        double angle = 2 * Math.PI * index / 37;
        return new Vec3d(Math.round(-300 * Math.sin(angle)) / 100.0, 0, Math.round(-300 * Math.cos(angle)) / 100.0);
    }).toList();
    private final ServerWorld world;
    private final Consumer<Entity> spawn, remove;
    private final ObjIntConsumer<ServerPlayerEntity> skillDamage;
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Ripple> ripples = new ArrayList<>();

    public LamdaOrdnance(ServerWorld world, Consumer<Entity> spawn, Consumer<Entity> remove,
                         ObjIntConsumer<ServerPlayerEntity> skillDamage) {
        this.world = world;
        this.spawn = spawn;
        this.remove = remove;
        this.skillDamage = skillDamage;
    }

    void missile(Vec3d at, float yaw, float pitch, List<ServerPlayerEntity> active) {
        var target = active.stream().filter(LamdaOrdnance::adventurer)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
        if (target == null) return;
        PlParticles.otherLevels(world, ParticleTypes.LAVA, at, 3, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 3, -1, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at, 5, -1, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, at, 10, -1, 0.1, 0.1, 0.1, 0);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 2, 1);
        for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, at, 2, 2);
        var random = world.getRandom();
        Vec3d objective = new Vec3d(Math.floor(target.getX()) + random.nextBetween(-1, 1) + 0.5,
                Math.floor(target.getY()) + random.nextBetween(0, 2), Math.floor(target.getZ()) + random.nextBetween(-1, 1) + 0.5);
        bullets.add(new Bullet(new MissilePose(at, yaw, pitch), objective));
    }

    private static boolean adventurer(ServerPlayerEntity player) {
        return player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    void ripple(Vec3d at) {
        ripples.add(new Ripple(at));
        sound(SoundEvents.ITEM_TOTEM_USE, at, 2, 1);
        sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, at, 2, 1);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 5, -1, 3);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
    }

    void sprintWarning(LamdaPose start) {
        var flat = start.horizontal();
        Vec3d step = flat.forward(0.5).subtract(flat.at());
        Vec3d left = flat.offset(-2, 0, 0);
        Vec3d right = flat.offset(2, 0, 0);
        for (int index = 0; index <= 50; index++) {
            PlParticles.mapCue(world, WARNING, left, 1, 0, 0, 0, 10000);
            PlParticles.mapCue(world, WARNING, right, 1, 0, 0, 0, 10000);
            left = left.add(step);
            right = right.add(step);
        }
    }

    void sprintStep(LamdaPose start) {
        PlParticles.otherLevels(world, ParticleTypes.INSTANT_EFFECT, start.offset(0, 1.5, 0), 20, -1, 1, 1, 1, 1);
        PlParticles.otherLevels(world, ParticleTypes.INSTANT_EFFECT, start.offset(0, 1.5, 1.5), 20, -1, 1, 1, 1, 1);
        sound(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), start.at(), 2, 0);
        sound(SoundEvents.ITEM_TRIDENT_THROW.value(), start.at(), 2, 1);
    }

    void sprintStop(Vec3d at) {
        Vec3d puff = at.add(0, 1.5, 0);
        PlParticles.otherLevels(world, ParticleTypes.WHITE_SMOKE, puff, 50, -1, 1, 1, 1, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.GUST_EMITTER_LARGE, puff, 1, -1, 0);
        sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 2, 2);
        sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, at, 2, 2);
        for (double height : new double[]{1, 0.5, 1.5}) {
            Vec3d ring = at.add(0, height, 0);
            for (Vec3d direction : SPRINT_STOP_DIRECTIONS) {
                PlParticles.otherLevels(world, ParticleTypes.POOF, ring, 0, -1, direction.x, direction.y, direction.z, 0.2);
            }
        }
    }

    public void tick(List<ServerPlayerEntity> active) {
        bullets.removeIf(bullet -> bullet.tick(active));
        ripples.removeIf(ripple -> ripple.tick(active));
    }

    public void clear() {
        bullets.forEach(bullet -> remove.accept(bullet.display));
        bullets.clear();
        ripples.clear();
    }

    private boolean pass(Vec3d at) { return WeaponBlocks.penetrable(world.getBlockState(BlockPos.ofFloored(at))); }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.HOSTILE, volume, pitch);
    }

    private final class Bullet {
        private final ItemDisplayEntity display;
        private final Vec3d objective;
        private MissilePose pose;
        private int age;

        Bullet(MissilePose pose, Vec3d objective) {
            this.pose = pose;
            this.objective = objective;
            display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
            ((DisplayItem) display).zb$item(Items.SPYGLASS.getDefaultStack());
            var transform = (DisplayTransform) display;
            transform.zb$glow(0xffffff);
            transform.zb$transform(new AffineTransformation(null, new Quaternionf().rotationX(1.57f), new Vector3f(1.5f, 1, 1.5f), null));
            display.setGlowing(true);
            moveDisplay();
            spawn.accept(display);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            // The smoke, hit and obstacle checks all use the transform at the start of this tick.
            MissilePose start = pose;
            pose = start.advance(++age, objective);
            moveDisplay();
            Vec3d at = start.at();
            PlParticles.otherLevels(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 1, -1, 0);
            boolean hit = false;
            for (var player : active) {
                if (!adventurer(player) || player.squaredDistanceTo(at) > 4) continue;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
                sparks(at);
                skillDamage.accept(player, 160);
                hit = true;
            }
            if (!hit && age <= 200 && pass(start.offset(0.75))) return false;
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
            sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 1);
            Vec3d behind = start.offset(-0.75);
            // The rear cue runs on the projectile, so it does not deal a second hit to the player.
            if (active.stream().anyMatch(player -> player.squaredDistanceTo(behind) <= 6.25)) sparks(behind);
            remove.accept(display);
            return true;
        }

        private void moveDisplay() { display.refreshPositionAndAngles(pose.at(), pose.yaw(), pose.pitch()); }
    }

    private void sparks(Vec3d at) {
        PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 10, -1, 0.2, 0.2, 0.2, 0.2);
    }

    record MissilePose(Vec3d at, float yaw, float pitch) {
        MissilePose advance(int age, Vec3d objective) {
            if (age > 20) return new MissilePose(offset(0.7), yaw, pitch);
            var start = new LamdaPose(at, yaw, pitch);
            var lead = new LamdaPose(start.forward(2), yaw, pitch);
            Vec3d aim = lead.facing(objective).forward(1);
            Vec3d next = start.facing(aim).forward(0.7);
            var facing = new LamdaPose(next, yaw, pitch).facing(aim);
            return new MissilePose(next, facing.yaw(), facing.pitch());
        }

        Vec3d offset(double length) { return new LamdaPose(at, yaw, pitch).forward(length); }
    }

    private final class Ripple {
        private final Vec3d center;
        private int age;

        Ripple(Vec3d center) { this.center = center; }

        boolean tick(List<ServerPlayerEntity> active) {
            if (++age % 2 == 0) {
                // Each impact actor emits from its prior position before advancing a block.
                double reach = age / 2 - 1;
                for (int index = 0; index < 16; index++) {
                    float yaw = (index <= 8 ? index : 8 - index) * 22.5f;
                    float angle = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
                    Vec3d at = center.add(MathHelper.cos(angle) * reach, 0, MathHelper.sin(angle) * reach);
                    PlParticles.mapCue(world, ParticleTypes.SWEEP_ATTACK, at.add(0, 0.2, 0), 2, 0, 0, 0, 0);
                    sound(SoundEvents.BLOCK_COPPER_BREAK, at, 2, 1);
                    for (var player : active) if (!player.isSpectator() && player.squaredDistanceTo(at) <= 4) {
                        skillDamage.accept(player, 250);
                    }
                }
            }
            return age >= 20;
        }
    }

}
