package zb.pl.mob;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.GunModule;

/** Electrification locks an eight-sample plasma beam at the start of each cast. */
final class CreationElectrification {
    private final ServerWorld world;
    private final GunModule guns;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Map<MobEntity, Integer> charge = new HashMap<>();
    private final Map<MobEntity, Beam> beams = new LinkedHashMap<>();

    CreationElectrification(ServerWorld world, GunModule guns, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.guns = guns;
        this.damage = damage;
    }

    void tickFighter(MobEntity body, List<ServerPlayerEntity> active) {
        int next = charge.getOrDefault(body, 0) + 1;
        if (next <= 130) next += world.getRandom().nextBetween(0, 2);
        if (next <= 150) {
            charge.put(body, next);
            return;
        }
        charge.put(body, 0);
        if (!(body.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !target.isAlive()
                || target.isSpectator() || target.squaredDistanceTo(body) > 64) return;
        Vec3d feet = body.getPos();
        var origin = feet.add(FunctionLaserEffects.localOffset(body.getYaw(), body.getPitch(), 1.5, 1));
        var ray = FunctionLaserEffects.face(feet, target.getPos());
        beams.put(body, new Beam(origin, ray));
        sound(SoundEvents.ENTITY_ENDERMAN_DEATH, feet, 1.5f, 2);
        body.setAiDisabled(true);
        GravityVortices.anchor(body, true);
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 255, false, false));
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, StatusEffectInstance.INFINITE, 0, false, false));
        resistance(body, 100);
    }

    void tick(List<ServerPlayerEntity> active) {
        beams.entrySet().removeIf(entry -> {
            var body = entry.getKey();
            if (!body.isAlive()) return true;
            if (!entry.getValue().advance(active)) return false;
            body.clearStatusEffects();
            body.setAiDisabled(false);
            GravityVortices.anchor(body, false);
            resistance(body, 0);
            return true;
        });
    }

    void remove(MobEntity body) {
        charge.remove(body);
        beams.remove(body);
    }

    void clear() {
        charge.clear();
        beams.clear();
    }

    private void resistance(MobEntity body, int percent) {
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(percent / 100.0);
        guns.gunResistance(body, percent);
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Beam {
        private final Vec3d origin, forward;
        private final long bornAt = world.getTime();
        private int age;

        Beam(Vec3d origin, Vec3d forward) {
            this.origin = origin;
            this.forward = forward;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (world.getTime() == bornAt) return false;
            if (age == 1) cue(ParticleTypes.SONIC_BOOM);
            if (age == 10) {
                sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, origin, 2, 2);
                sound(SoundEvents.BLOCK_BEACON_ACTIVATE, origin, 2, 1);
                cue(ParticleTypes.FLASH);
            }
            if (age >= 10) trace(active);
            return ++age > 40;
        }

        private void cue(ParticleEffect particle) {
            world.spawnParticles(particle, false, false, origin.x, origin.y, origin.z, 0, 0, 0, 0, 0);
        }

        private void trace(List<ServerPlayerEntity> active) {
            Vec3d sample = origin;
            for (int step = 0; step < 8; step++) {
                PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, sample, 1, -1, 0.25, 0.25, 0.25, 0.1);
                PlParticles.otherLevels(world, ParticleTypes.ENCHANTED_HIT, sample, 1, 1, 0.25, 0.25, 0.25, 0);
                PlParticles.otherLevels(world, ParticleTypes.FIREWORK, sample, 1, -1, 0.25, 0.25, 0.25, 0.01);
                var contact = sample.subtract(0, 1, 0);
                for (var player : active) {
                    if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(contact) > 2.25) continue;
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1));
                    damage.accept(player, 60);
                }
                if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(sample)))) return;
                sample = sample.add(forward);
            }
        }
    }
}
