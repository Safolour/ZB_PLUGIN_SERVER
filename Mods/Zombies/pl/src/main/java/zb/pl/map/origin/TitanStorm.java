package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Titan's independent delayed thunder circles can finish during the return transition. */
final class TitanStorm {
    private static final Text CAUSE = Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.titan"),
            Text.translatable("zb.zombie.name.creation.titan.lightning"));
    private static final DustColorTransitionParticleEffect CHARGE = new DustColorTransitionParticleEffect(0xff000000, 0xffff0000, 1.5f);
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final List<Strike> strikes = new ArrayList<>();
    private int secondBatch;

    TitanStorm(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    void start() {
        batch();
        secondBatch = 10;
    }

    void tick(List<ServerPlayerEntity> active) {
        strikes.removeIf(strike -> strike.tick(active));
        if (secondBatch > 0 && --secondBatch == 0) batch();
    }

    void clear() {
        strikes.forEach(strike -> effects.remove(strike.circle));
        strikes.clear();
        secondBatch = 0;
    }

    private void batch() {
        var random = world.getRandom();
        for (int index = 0; index < 4; index++) {
            var at = new Vec3d(random.nextBetween(3410, 3560) * 0.1, 92, random.nextBetween(1340, 1680) * 0.1);
            strikes.add(new Strike(at, random.nextBetween(40, 70)));
        }
    }

    private final class Strike {
        final Vec3d at;
        final ItemDisplayEntity circle;
        int remaining;

        Strike(Vec3d at, int ticks) {
            this.at = at;
            remaining = ticks;
            circle = effects.authoredDisplay(at.add(0, 0.6, 0), "origin_circle",
                    new AffineTransformation(null, null, new Vector3f(6, 2, 6), null), 0);
            effects.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 1.5f, 2);
            particles(ParticleTypes.FLASH, at.add(0, 0.3, 0), 1, 0, 0, 0, 0.3);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            circle.setYaw(circle.getYaw() + 20);
            particles(CHARGE, at.add(0, 3.3, 0), 20, 0, 5, 0, 0);
            particles(ParticleTypes.SQUID_INK, at.add(0, 0.3, 0), 2, 0, 0, 0, 0.3);
            --remaining;
            if (remaining == 2) spark(active);
            else if (remaining == 1) effects.light(at, 1, true);
            else if (remaining == 0) {
                strike(active);
                effects.remove(circle);
                return true;
            }
            return false;
        }

        private void spark(List<ServerPlayerEntity> active) {
            effects.light(at, 1, true);
            var contact = new Box(at.add(-3, -3, -3), at.add(3, 9, 3));
            for (var player : active) {
                if (player.getBoundingBox().intersects(contact)) damage.hit(player, 50, CAUSE);
            }
        }

        private void strike(List<ServerPlayerEntity> active) {
            effects.light(at, 3, true);
            effects.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 1);
            effects.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 0);
            var burst = at.add(0, 0.3, 0);
            particles(ParticleTypes.END_ROD, burst, 10, 0, 0, 0, 0.3);
            particles(ParticleTypes.FLASH, burst, 1, 0, 0, 0, 0.3);
            particles(ParticleTypes.FLAME, burst, 10, 0, 0, 0, 0.3);
            particles(ParticleTypes.LAVA, burst, 10, 0, 0, 0, 0.3);
            particles(ParticleTypes.EXPLOSION, burst, 5, 0, 0, 0, 5);
            ring(world.getRandom().nextBetween(-180, 179), world.getRandom().nextBetween(-90, 90));
            for (var player : active) {
                if (player.squaredDistanceTo(at) > 9) continue;
                damage.hit(player, 200, CAUSE);
                if (player.isSpectator() || player.hasVehicle()) continue;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 2, false, false));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0, false, false));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 0, false, false));
            }
        }

        private void ring(int yaw, int pitch) {
            var center = new Vec3d(fixed(at.x), fixed(at.y + 1), fixed(at.z));
            for (var direction : ringDirections(center, yaw, pitch)) {
                particles(ParticleTypes.FIREWORK, center, 0, direction.x, direction.y, direction.z, 0.4);
            }
        }

        private void particles(ParticleEffect particle, Vec3d point, int count, double dx, double dy, double dz, double speed) {
            PlParticles.otherLevelsWithin(world, particle, at, point, 80, count, count, dx, dy, dz, speed);
        }
    }

    static List<Vec3d> ringDirections(Vec3d center, int yaw, int pitch) {
        var forward = FunctionLaserEffects.forward(yaw, pitch);
        var up = FunctionLaserEffects.forward(yaw, pitch - 90);
        var left = forward.crossProduct(up).negate();
        var directions = new ArrayList<Vec3d>(35);
        for (int degrees = 10; degrees < 360; degrees += 10) {
            double angle = Math.toRadians(degrees);
            double x = Math.round(Math.sin(angle) * 1_000_000) * 0.000001;
            double y = Math.round(Math.cos(angle) * 1_000_000) * 0.000001;
            var point = center.add(up.multiply(y)).add(left.multiply(x));
            directions.add(new Vec3d(delta(point.x, center.x), delta(point.y, center.y), delta(point.z, center.z)));
        }
        return directions;
    }

    private static double fixed(double value) { return MathHelper.floor(value * 10_000) * 0.0001; }

    private static double delta(double end, double start) {
        return (MathHelper.floor(end * 10_000) - MathHelper.floor(start * 10_000)) * 0.0001;
    }
}
