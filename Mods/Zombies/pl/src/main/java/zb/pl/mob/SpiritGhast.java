package zb.pl.mob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** The Spirit wave's hovering ghasts and their independent three-step fireballs. */
final class SpiritGhast {
    private static final int CHARGE = 150;
    private static final int HOVER_PERIOD = 80;
    private final ServerWorld world;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;
    private final BiPredicate<Vec3d, Integer> shelter;
    private final List<Fireball> fireballs = new ArrayList<>();

    SpiritGhast(ServerWorld world, ElementalReactions elements, MapHazardDamage.Router damage, BiPredicate<Vec3d, Integer> shelter) {
        this.world = world;
        this.elements = elements;
        this.damage = damage;
        this.shelter = shelter;
    }

    static void conceal(MobEntity ghast) {
        ghast.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 20, 0, false, false, false));
    }

    void tickBody(MobEntity ghast, State state, List<ServerPlayerEntity> active) {
        ++state.hover;
        if (++state.arrivalAge <= 2) return;
        var at = ghast.getPos();
        if (state.arrivalAge == 3) at = new Vec3d(at.x, 95, at.z);
        if (state.arrivalAge == 20) ghast.removeStatusEffect(StatusEffects.INVISIBILITY);
        var facingFrom = at;
        var target = nearest(active, facingFrom);
        float yaw = target == null ? ghast.getYaw() : Rotation.facing(facingFrom, target.getEyePos()).yaw;
        if (active.stream().filter(SpiritGhast::eligible).anyMatch(player -> {
            double squaredDistance = player.squaredDistanceTo(facingFrom);
            return squaredDistance >= 16 && squaredDistance <= 10_000;
        })) {
            var step = at.add(FunctionLaserEffects.forward(yaw, 0).multiply(0.02));
            if (penetrable(step)) at = step;
        }
        at = at.add(0, hoverStep(state.hover), 0);
        if (state.hover == HOVER_PERIOD) state.hover = 0;
        ghast.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
        PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, at.add(0, 0.5, 0), 2, 1, 0.5, 0.5, 0.5, 0.05);
        state.charge = Math.min(CHARGE, state.charge + 1);
        var fireFrom = at;
        if (state.charge == CHARGE && active.stream().anyMatch(player -> eligible(player) && player.squaredDistanceTo(fireFrom) <= 10_000)) {
            shoot(at, yaw, active);
            state.charge = 0;
        }
    }

    private void shoot(Vec3d at, float yaw, List<ServerPlayerEntity> active) {
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var origin = at.add(0, 1, 0).add(forward.multiply(0.1));
        var target = nearest(active, origin);
        if (target == null) return;
        var warning = at.subtract(forward);
        ArenaSound.at(world, at, SoundEvents.ENTITY_GHAST_SHOOT, SoundCategory.HOSTILE, 1.5f, 1);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, warning, 1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, warning, 10, 10, 0.2);
        fireballs.add(new Fireball(origin, Rotation.facing(origin, target.getEyePos()).forward().multiply(0.1)));
    }

    void death(Vec3d at) {
        var cue = at.add(0, 0.5, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, cue, 20, 20, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.GUST, cue, 1, 1, 0);
        ArenaSound.at(world, at, SoundEvents.ENTITY_GHAST_DEATH, SoundCategory.HOSTILE, 1.5f, 1, 0.35f, 80);
    }

    void tickFireballs(List<ServerPlayerEntity> active, boolean firelordRound) {
        fireballs.removeIf(fireball -> fireball.tick(active, firelordRound));
    }

    void clear() { fireballs.clear(); }

    private void explode(Vec3d at, List<ServerPlayerEntity> active, boolean firelordRound) {
        PlParticles.otherLevels(world, ParticleTypes.GUST_EMITTER_LARGE, at, 1, firelordRound ? chance() : -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at, 1, firelordRound ? chance() : -1, 0);
        var ring = at.add(0, 0.5, 0);
        for (var direction : ImpactRing.DIRECTIONS) {
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, ring, 0,
                    firelordRound ? chance(0) : 0, direction.x, 0, direction.z, 0.1);
        }
        ArenaSound.at(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 2, 1);
        ArenaSound.at(world, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 2, 0);
        ArenaSound.at(world, at, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.HOSTILE, 2, 0);
        for (var player : active) {
            if (!eligible(player) || player.squaredDistanceTo(at) > 9) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 0, false, true, true));
            elements.applyToPlayer(player, FireElement.SPIRIT, false);
            damage.hit(MapHazardDamage.Hazard.SPIRIT_GHAST_BOLT, player, 80);
        }
    }

    private int chance() { return chance(1); }

    private int chance(int count) { return world.getRandom().nextBoolean() ? count : -1; }

    private boolean penetrable(Vec3d at) {
        var block = BlockPos.ofFloored(at);
        return world.isChunkLoaded(block) && GunModule.penetrable(world.getBlockState(block));
    }

    private static double hoverStep(int phase) {
        double perTick = Math.TAU / HOVER_PERIOD;
        return Math.round(70_000_000 * (Math.sin(phase * perTick) - Math.sin((phase - 1) * perTick))) / 100_000_000.0;
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> active, Vec3d at) {
        return active.stream().filter(SpiritGhast::eligible).min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
    }

    static final class State {
        int arrivalAge, hover, charge;
    }

    private final class Fireball {
        final Vec3d stride;
        Vec3d at;
        int age;

        Fireball(Vec3d at, Vec3d stride) {
            this.at = at;
            this.stride = stride;
        }

        boolean tick(List<ServerPlayerEntity> active, boolean firelordRound) {
            for (int sample = 0; sample < 3; sample++) {
                if (firelordRound && shelter.test(at, 80)) return true;
                if (!penetrable(at) || active.stream().anyMatch(player -> eligible(player) && player.squaredDistanceTo(at) <= 1)) {
                    explode(at, active, firelordRound);
                    return true;
                }
                PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 1, 1, 0);
                at = at.add(stride);
            }
            return ++age >= 67;
        }
    }

    private record Rotation(float yaw, float pitch) {
        Vec3d forward() { return FunctionLaserEffects.forward(yaw, pitch); }

        static Rotation facing(Vec3d from, Vec3d to) {
            var delta = to.subtract(from);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            return new Rotation(yaw, pitch);
        }
    }
}
