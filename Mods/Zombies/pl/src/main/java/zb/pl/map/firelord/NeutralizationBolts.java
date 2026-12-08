package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** Handles the neutralization ghast's ranged attack and in-flight bolts. */
final class NeutralizationBolts {
    private static final int READY = 250;
    private static final DustParticleEffect CHARGE = new DustParticleEffect(0xff7b00, 1);
    private static final double[] RING_X = {1, 0.866, 0.5, 0, -0.5, -0.866, -1, -0.866, -0.5, 0, 0.5, 0.866};
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordShelter shelter;
    private final SkillDamage.Sink damage;
    private final BiConsumer<Vec3d, Integer> damageMobs;
    private final List<Bolt> bolts = new ArrayList<>();
    private int charge;

    NeutralizationBolts(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter,
                        SkillDamage.Sink damage, BiConsumer<Vec3d, Integer> damageMobs) {
        this.world = world;
        this.visuals = visuals;
        this.shelter = shelter;
        this.damage = damage;
        this.damageMobs = damageMobs;
    }

    void spawned() { charge = 40; }
    void resetCharge() { charge = 0; }
    void clear() { bolts.clear(); resetCharge(); }

    void tickCharge(GhastEntity body, List<ServerPlayerEntity> active) {
        if (charge < READY) ++charge;
        if (charge < 210) return;
        var muzzle = body.getPos().add(FirelordProjectiles.direction(body.getYaw(), 0).multiply(2.85));
        if (charge < READY) {
            if (charge == 230) {
                var sound = body.getPos().subtract(0, 1, 0);
                visuals.sound(SoundEvents.ENTITY_GHAST_WARN, SoundCategory.HOSTILE, sound, 3, 1);
                visuals.sound(SoundEvents.ENTITY_GHAST_HURT, SoundCategory.HOSTILE, sound, 3, 0);
            }
            PlParticles.otherLevels(world, CHARGE, muzzle, 2, 1, 0.5, 0.5, 0.5, 0);
            return;
        }
        var target = active.stream().filter(player -> player.getWorld() == world && adventure(player))
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(muzzle))).orElse(null);
        if (target == null) return;
        particle(ParticleTypes.FLASH, muzzle, 0);
        particle(ParticleTypes.EXPLOSION, muzzle, 0);
        PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, muzzle, 20, 10, 0.3);
        visuals.sound(SoundEvents.ENTITY_GHAST_SHOOT, SoundCategory.HOSTILE, muzzle, 3, 1);
        bolts.add(new Bolt(muzzle, FirelordProjectiles.fireDirection(muzzle, target.getEyePos(), 0, false).multiply(0.25)));
        resetCharge();
    }

    void tickBolts(List<ServerPlayerEntity> active) { bolts.removeIf(bolt -> bolt.advance(active)); }

    private static boolean adventure(ServerPlayerEntity player) {
        return player.isAlive() && !player.isRemoved() && player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    private void particle(ParticleEffect effect, Vec3d at, double speed) {
        PlParticles.otherLevels(world, effect, at, 1, visuals.fewerChance(1), speed);
    }

    private final class Bolt {
        private Vec3d at;
        private final Vec3d step;
        private int age;

        private Bolt(Vec3d at, Vec3d step) {
            this.at = at;
            this.step = step;
        }

        private boolean advance(List<ServerPlayerEntity> active) {
            var previous = at;
            particle(ParticleTypes.SOUL_FIRE_FLAME, previous, 0.02);
            particle(ParticleTypes.GLOW, previous, 0.02);
            particle(ParticleTypes.FLASH, previous, 100);
            for (int offset = 0; offset < 3; offset++) {
                int index = (age + offset) % 12;
                PlParticles.otherLevels(world, ParticleTypes.END_ROD, previous, 0, visuals.fewerChance(0),
                        RING_X[index], 0, RING_X[(index + 9) % 12], 0.1);
            }
            ++age;
            at = at.add(step);
            if (shelter.protects(at)) {
                impact(at, active);
                return true;
            }
            // Block and lifetime checks run at the pre-movement position.
            if (age < 160 && world.getBlockState(BlockPos.ofFloored(previous)).isIn(BlockTags.REPLACEABLE)) return false;
            impact(previous, active);
            return true;
        }

        private void impact(Vec3d origin, List<ServerPlayerEntity> active) {
            for (int index = 0; index < 2; index++) {
                var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
                if (bolt != null) {
                    bolt.setPosition(origin);
                    world.spawnEntity(bolt);
                }
            }
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, origin, 10, 5, 3);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, origin, 50, 25, 0.3);
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, origin, 50, 25, 0.3);
            PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, origin, 50, 25, 0.3);
            particle(ParticleTypes.GUST_EMITTER_LARGE, origin, 0);
            var category = SoundCategory.HOSTILE;
            var thunder = SoundEvents.ITEM_TRIDENT_THUNDER.value();
            visuals.sound(thunder, category, origin, 2, 1.5f);
            visuals.sound(thunder, category, origin, 2, 2);
            visuals.sound(thunder, category, origin, 2, 0);
            visuals.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, category, origin, 2, 0);
            visuals.sound(SoundEvents.ITEM_TOTEM_USE, category, origin, 2, 1);
            visuals.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), category, origin, 2, 0);
            visuals.sound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), category, origin, 2, 0);
            if (shelter.near(origin, 10)) shelter.hit(5000);
            for (var player : active) {
                if (!adventure(player) || player.squaredDistanceTo(origin) > 25 || shelter.protects(player.getPos())) continue;
                damage.hit(player, 90, null);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 200, 0, false, false));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 2, false, false));
            }
            damageMobs.accept(origin, 5000);
        }
    }
}
