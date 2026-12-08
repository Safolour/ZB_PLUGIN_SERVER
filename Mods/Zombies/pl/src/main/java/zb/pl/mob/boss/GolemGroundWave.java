package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** The entrance and ground-strike waves keep their original directions and run independently of the golem. */
public final class GolemGroundWave {
    private static final DustParticleEffect WARNING = new DustParticleEffect(0xff0000, 1);
    private static final int[] SWEEP_OFFSETS = {0, -1, 1, -2, 2};
    private static final float[] LANDING_ANGLES = {0, 22.5f, 45, 67.5f, 90, 112.5f, 135, 157.5f, 180,
            -22.5f, -45, -67.5f, -90, -112.5f, -135, -157.5f};
    private static final List<Vec3d> LANDING_DIRECTIONS = landingDirections();

    private enum Pattern {
        LANDING(20, 12, 4), STRIKE(80, 6, 9);

        final int duration, damage, radiusSquared;
        Pattern(int duration, int damage, int radiusSquared) {
            this.duration = duration;
            this.damage = damage;
            this.radiusSquared = radiusSquared;
        }
    }
    private final ServerWorld world;
    private final LivingEntity owner;
    private final Vec3d origin;
    private final Pattern pattern;
    private final List<Vec3d> directions;
    private final Vec3d side;
    private int age;

    private GolemGroundWave(ServerWorld world, LivingEntity owner, Vec3d origin, Pattern pattern, List<Vec3d> directions, Vec3d side) {
        this.world = world;
        this.owner = owner;
        this.origin = origin;
        this.pattern = pattern;
        this.directions = directions;
        this.side = side;
    }

    static GolemGroundWave strike(ServerWorld world, LivingEntity owner, Vec3d at, float yaw) {
        var wave = new GolemGroundWave(world, owner, at, Pattern.STRIKE, List.of(Vec3d.fromPolar(0, yaw)), Vec3d.fromPolar(0, yaw - 90));
        wave.sound(at, SoundEvents.ENTITY_PLAYER_BIG_FALL, 1);
        wave.sound(at, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0);
        wave.sound(at, SoundEvents.ITEM_TOTEM_USE, 1);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at, 1, -1, 0);
        wave.landingParticles(at);
        return wave;
    }

    static GolemGroundWave landing(ServerWorld world, LivingEntity owner, Vec3d at) {
        var center = at.subtract(0, 3, 0);
        var wave = new GolemGroundWave(world, owner, center, Pattern.LANDING, LANDING_DIRECTIONS, Vec3d.ZERO);
        wave.sound(center, SoundEvents.ITEM_TOTEM_USE, 1);
        wave.sound(center, SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, 1);
        wave.landingParticles(center);
        wave.sound(at, SoundEvents.ENTITY_PLAYER_BIG_FALL, 1);
        wave.sound(at, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at, 1, -1, 0);
        return wave;
    }

    private static List<Vec3d> landingDirections() {
        var directions = new ArrayList<Vec3d>(LANDING_ANGLES.length);
        for (float angle : LANDING_ANGLES) directions.add(Vec3d.fromPolar(0, angle));
        return List.copyOf(directions);
    }

    private void landingParticles(Vec3d at) {
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 5, -1, 3);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
    }

    static void warn(ServerWorld world, Vec3d origin, float yaw) {
        Vec3d side = Vec3d.fromPolar(0, yaw - 90).multiply(2);
        Vec3d halfStep = Vec3d.fromPolar(0, yaw).multiply(0.5);
        for (int point = 0; point <= 50; point++) {
            var center = origin.add(halfStep.multiply(point));
            PlParticles.mapCue(world, WARNING, center.subtract(side), 1, 0, 0, 0, 10000);
            PlParticles.mapCue(world, WARNING, center.add(side), 1, 0, 0, 0, 10000);
        }
    }

    /** Each even tick samples the current point before the authored one-block step. */
    public boolean tick(List<ServerPlayerEntity> active) {
        ++age;
        if (age % 2 == 0) {
            double distance = age / 2 - 1;
            for (var heading : directions) impact(origin.add(heading.multiply(distance)), heading, active);
        }
        return age < pattern.duration;
    }

    private void impact(Vec3d at, Vec3d heading, List<ServerPlayerEntity> active) {
        Vec3d effects = at.add(0, 0.2, 0);
        if (pattern == Pattern.STRIKE) {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effects.add(heading.multiply(0.2)), 1, -1, 0);
            for (int offset : SWEEP_OFFSETS) sweep(effects.add(side.multiply(offset)));
        } else sweep(effects);
        sound(at, SoundEvents.BLOCK_COPPER_BREAK, 1);
        for (var player : active) {
            if (player.squaredDistanceTo(at) > pattern.radiusSquared) continue;
            if (pattern == Pattern.STRIKE) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
                PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, player.getPos().add(0, 1, 0), 10, -1, 0.2, 0.2, 0.2, 0.2);
            }
            player.damage(world, world.getDamageSources().mobAttack(owner), pattern.damage);
        }
    }

    private void sweep(Vec3d at) { PlParticles.mapCue(world, ParticleTypes.SWEEP_ATTACK, at, 2, 0, 0, 0, 0); }

    private void sound(Vec3d at, SoundEvent event, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, 2, pitch);
    }
}
