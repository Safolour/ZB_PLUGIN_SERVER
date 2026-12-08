package zb.pl.mob;

import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** Crimson and Warped fire bodies, directional trails and bursts. */
final class NetherFlames {
    private static final List<Vec3d> BURST = ImpactRing.directions(25, 2);
    private static final float[][] SOUL_FRAMES = {
            {0.6f, 1.2f, -0.3f}, {0.55f, 1.1f, -0.25f}, {0.5f, 1f, -0.2f}, {0.45f, 0.9f, -0.2f}
    };
    private final ServerWorld world;
    private final NetherProjectiles projectiles;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;
    private boolean firelord;

    NetherFlames(ServerWorld world, NetherProjectiles projectiles, ElementalReactions elements, MapHazardDamage.Router damage) {
        this.world = world;
        this.projectiles = projectiles;
        this.elements = elements;
        this.damage = damage;
    }

    void firelord(boolean active) { firelord = active; }

    void tickZombie(Vec3d feet, int age, boolean soul) {
        if (soul && age % 5 == 2) PlParticles.otherLevels(world, ParticleTypes.SOUL, feet, 1, reduced(1), 0);
        if (age % 5 == 0) PlParticles.otherLevels(world, soul ? ParticleTypes.GLOW : ParticleTypes.DRIPPING_LAVA,
                feet, 1, reduced(1), 0);
    }

    int tickFlame(MobEntity mob, int age, boolean soul, List<Entity> effects) {
        var feet = mob.getPos();
        ++age;
        if (age == 2) {
            if (soul) spawnModels(feet, effects);
            else mob.setFireTicks(72_000);
        } else if (age >= 3) {
            if (soul && !effects.isEmpty()) {
                var previousFeet = effects.getFirst().getPos();
                for (int i = 1; i < effects.size(); i++) effects.get(i).setPosition(previousFeet.add(0, i * 0.5, 0));
                effects.getFirst().setPosition(feet);
            }
            var direction = ImpactRing.BODY_SPIRAL[soul ? 10 - age : age - 3];
            for (int height = 0; height <= 1; height++) {
                for (int index = 0; index < direction.length; index += 2) {
                    PlParticles.otherLevels(world, particle(soul), feet.add(0, height, 0), 0, reduced(0),
                            direction[index], 1.5, direction[index + 1], 0.1);
                }
            }
        }
        return age == 10 ? 3 : age;
    }

    private void spawnModels(Vec3d feet, List<Entity> effects) {
        for (var frame : SOUL_FRAMES) {
            var model = projectiles.display(Blocks.SOUL_FIRE, feet, frame[0], frame[1], 0.01f);
            var transform = (DisplayTransform) model;
            transform.zb$transform(new AffineTransformation(new Vector3f(frame[2], 0, 0), null,
                    new Vector3f(frame[0], frame[1], 0.01f), null));
            transform.zb$billboard(DisplayEntity.BillboardMode.VERTICAL);
            effects.add(model);
        }
    }

    void hurt(Vec3d at, boolean soul) {
        PlParticles.otherLevels(world, soul ? ParticleTypes.TRIAL_SPAWNER_DETECTION_OMINOUS : ParticleTypes.TRIAL_SPAWNER_DETECTION,
                at.add(0, 1, 0), 20, firelord ? 10 : -1, 0.1);
        sound(SoundEvents.BLOCK_FIRE_EXTINGUISH, at, 1, 2);
        sound(SoundEvents.ENTITY_PLAYER_HURT, at, 1.5f, 1);
    }

    void death(Vec3d at, boolean soul, List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > 9) continue;
            if (!soul) elements.ignite(player, firelord);
            elements.applyToPlayer(player, soul ? FireElement.WARPED : FireElement.CRIMSON, false);
            damage.hit(soul ? MapHazardDamage.Hazard.SOUL_FLAME : MapHazardDamage.Hazard.CRIMSON_FLAME, player, soul ? 40 : 30);
        }
        sound(SoundEvents.ENTITY_BLAZE_SHOOT, at, 1.5f, 0);
        sound(SoundEvents.BLOCK_LAVA_EXTINGUISH, at, 1.5f, 1);
        sound(SoundEvents.ENTITY_CAT_HISS, at, 1.5f, 1);
        if (soul) {
            sound(SoundEvents.ENTITY_WOLF_SHAKE, at, 1.5f, 1);
            sound(SoundEvents.ENTITY_WOLF_SHAKE, at, 1.5f, 0);
        }
        var center = at.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 1, firelord ? reduced(1) : 1, 0);
        if (soul) PlParticles.otherLevels(world, ParticleTypes.FLASH, center, 1, reduced(1), 0);
        var ground = at.add(0, 0.1, 0);
        var particle = particle(soul);
        PlParticles.otherLevels(world, particle, ground, 10, firelord ? 5 : -1, 0.2);
        for (var direction : BURST) {
            PlParticles.otherLevels(world, particle, ground, 0, reduced(0), direction.x, 0, direction.z, 0.1);
        }
    }

    private int reduced(int count) { return firelord && world.getRandom().nextBoolean() ? count : -1; }
    private static ParticleEffect particle(boolean soul) { return soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME; }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }
}
