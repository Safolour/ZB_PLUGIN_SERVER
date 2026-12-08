package zb.pl.map.origin;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The two eyes sweep separately and share one hit per player for the duration of the cast. */
final class TitanScatter {
    private static final int FIRST_SWEEP = 20;
    private static final int FINISH = 45;
    private static final TagKey<Block> PASSABLE = TagKey.of(RegistryKeys.BLOCK, Identifier.of("zb_pl", "p5_projectile_pass"));
    private final ServerWorld world;
    private final SkillDamage.Sink damage;
    private final Set<UUID> hit = new HashSet<>();
    private int age = -1;
    private float yaw;

    TitanScatter(ServerWorld world, SkillDamage.Sink damage) {
        this.world = world;
        this.damage = damage;
    }

    boolean active() { return age >= 0; }

    void start(OriginFighter titan, ServerPlayerEntity target) {
        age = 0;
        hit.clear();
        var body = titan.body;
        float facing = OriginTargeting.Rotation.facing(body.getPos(), target.getPos()).yaw();
        yaw = (float) (MathHelper.floor(facing * 1000.0) * 0.001);
        titan.move(body.getPos(), facing);
        body.setPitch(90);
        body.setAiDisabled(true);
        for (var viewer : world.getPlayers()) {
            viewer.sendMessage(Text.translatable("zb.zombie.titan.tellraw.1", titan.name), false);
            MatchNotices.laserWarning(viewer, Text.translatable("zb.zombie.titan.title.1"), 40);
            ArenaSound.personal(viewer, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
    }

    /** Reports the last beat so the encounter can restore the other active skill's glow. */
    boolean tick(OriginFighter titan, List<ServerPlayerEntity> active) {
        ++age;
        titan.body.setVelocity(Vec3d.ZERO);
        if (age >= FINISH) {
            clear(titan);
            return true;
        }
        if (age >= FIRST_SWEEP) sweep(titan, active);
        return false;
    }

    private void sweep(OriginFighter titan, List<ServerPlayerEntity> active) {
        var frame = OriginGeometry.scatter()[age - FIRST_SWEEP];
        float pitch = (float) frame[2];
        titan.body.setYaw(yaw);
        titan.body.setHeadYaw(yaw);
        titan.body.setBodyYaw(yaw);
        titan.body.setPitch(pitch);
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var up = FunctionLaserEffects.forward(yaw, -90);
        var left = forward.crossProduct(up).negate();
        var center = titan.body.getPos().add(up.multiply(frame[0])).add(forward.multiply(frame[1]));
        var beam = FunctionLaserEffects.forward(yaw, pitch);
        var cause = Text.translatable("zb.zombie.name.using", titan.name, Text.translatable("zb.zombie.laser"));
        trace(center.subtract(left), beam, active, cause);
        trace(center.add(left), beam, active, cause);
    }

    private void trace(Vec3d sample, Vec3d forward, List<ServerPlayerEntity> active, Text cause) {
        var half = forward.multiply(0.5);
        var quarter = forward.multiply(0.25);
        for (int step = 0; step < 128; step++) {
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, sample, 1, 1, 0.1, 0.1, 0.1, 100_000);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, sample.subtract(quarter), 1, -1, 0.1, 0.1, 0.1, 100_000);
            if (!world.getBlockState(BlockPos.ofFloored(sample)).isIn(PASSABLE)) {
                impact(sample, half);
                return;
            }
            var feet = sample.subtract(0, 0.9, 0);
            for (var player : active) {
                if (player.squaredDistanceTo(feet) > 1.2 * 1.2 || !hit.add(player.getUuid())) continue;
                damage.hit(player, 350, cause);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 1));
            }
            sample = sample.add(half);
        }
    }

    private void impact(Vec3d sample, Vec3d half) {
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, sample, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, sample, 3, -1, 0.1, 0.1, 0.1, 0);
        PlParticles.otherLevels(world, ParticleTypes.FALLING_LAVA, sample.subtract(half), 10, -1, 0.25, 0.25, 0.25, 0);
        ArenaSound.at(world, sample, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1.5f, 1.5f);
    }

    void clear(OriginFighter titan) {
        if (active()) titan.body.setAiDisabled(false);
        age = -1;
        hit.clear();
    }
}
