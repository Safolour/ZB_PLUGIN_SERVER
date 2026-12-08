package zb.pl.mob.boss;

import net.minecraft.block.Blocks;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** The hull's impact cues and the navigation body's defeat cues have distinct origins. */
final class LamdaEffects {
    private static final BlockStateParticleEffect IRON = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.getDefaultState());

    private LamdaEffects() {}

    static void hurt(ServerWorld world, Vec3d hitbox, boolean firstHit) {
        Vec3d effects = hitbox.add(0, 1.2, 0);
        if (firstHit) {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effects, 1, -1, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, effects, 3, -1, 0.2, 0.2, 0.2, 0);
            sound(world, hitbox, SoundEvents.ENTITY_IRON_GOLEM_HURT, 0.8f);
            sound(world, hitbox, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 1);
        }
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, effects, 10, -1, 0.3);
        PlParticles.otherLevels(world, IRON, effects, 30, 30, 0.5, 0.5, 0.5, 0.5);
        sound(world, hitbox, SoundEvents.ENTITY_PLAYER_HURT, 1);
    }

    static void defeat(ServerWorld world, Vec3d body) {
        Vec3d effects = body.add(0, 1.2, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effects, 10, -1, 3);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, effects, 1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, effects, 20, -1, 0.3);
        PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, effects, 50, -1, 1, 1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, effects, 30, -1, 0.5, 0.5, 0.5, 0.5);
        PlParticles.otherLevels(world, ParticleTypes.CLOUD, effects, 20, -1, 0.3, 0.3, 0.3, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.FLAME, effects, 20, -1, 0.2, 0.2, 0.2, 0.3);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, effects, 20, 20, 0.2, 0.2, 0.2, 0);
        sound(world, body, SoundEvents.ENTITY_WITHER_DEATH, 1.4f);
        sound(world, body, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 1);
        sound(world, body, SoundEvents.BLOCK_END_GATEWAY_SPAWN, 1);
    }

    private static void sound(ServerWorld world, Vec3d at, SoundEvent sound, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.HOSTILE, 2, pitch);
    }
}
