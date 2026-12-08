package zb.pl.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Ash and spirit archer shots, advanced independently of the skeleton who fired them. */
final class NetherArrows {
    private static final DustColorTransitionParticleEffect ASH_DUST = new DustColorTransitionParticleEffect(0xff000000, 0xffffffff, 1);
    private static final DustColorTransitionParticleEffect SPIRIT_DUST = new DustColorTransitionParticleEffect(0xffffffff, 0xff7f7f7f, 1.5f);
    private static final EntityAttributeModifier SPIRIT_CONTACT = new EntityAttributeModifier(
            Identifier.of("zb_pl", "spirit_skeleton_hit"), 1, EntityAttributeModifier.Operation.ADD_VALUE);
    private final ServerWorld world;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;
    private final BiPredicate<Vec3d, Integer> shelter;
    private final List<Arrow> arrows = new ArrayList<>();
    private boolean firelord;

    NetherArrows(ServerWorld world, ElementalReactions elements, MapHazardDamage.Router damage, BiPredicate<Vec3d, Integer> shelter) {
        this.world = world;
        this.elements = elements;
        this.damage = damage;
        this.shelter = shelter;
    }

    int tickCaster(MobEntity body, int time, boolean spirit, List<ServerPlayerEntity> active) {
        time += world.getRandom().nextInt(6) <= 1 ? 4 : 1;
        if (time <= (spirit ? 60 : 140)) return time;
        if (!(body.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target)
                || !eligible(target) || target.squaredDistanceTo(body) > 400) return 0;
        if (target.squaredDistanceTo(body) <= 100) {
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false, false));
        }
        launch(body, target, spirit);
        return 0;
    }

    void launch(MobEntity body, ServerPlayerEntity target, boolean spirit) {
        var feet = body.getPos();
        var cue = feet.add(0, 1.5, 0);
        particle(spirit ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.ASH, cue, spirit ? 5 : 20, -1,
                spirit ? 2 : 10, 0, 0.1);
        if (spirit && firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, cue, -1, 1, 0.1);
        ArenaSound.at(world, feet, SoundEvents.ENTITY_ALLAY_HURT, SoundCategory.RECORDS, 1.5f, 2);
        if (!spirit) ArenaSound.at(world, feet, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.RECORDS, 1, 1);
        if (spirit) {
            var delta = target.getPos().subtract(feet);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            arrows.add(new Arrow(feet.add(0, 1.5, 0), yaw, pitch, true));
            return;
        }
        for (int offset : new int[]{0, -10, 10}) {
            arrows.add(new Arrow(feet.add(0, 1.9, 0), body.getYaw() + offset, body.getPitch(), false));
        }
    }

    void tick(List<ServerPlayerEntity> active, boolean firelordRound) {
        firelord = firelordRound;
        arrows.removeIf(arrow -> arrow.tick(active));
    }

    void clear() { arrows.clear(); }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void particle(ParticleEffect type, Vec3d at, int full, int normalFewer, int reduced, double spread, double speed) {
        PlParticles.otherLevels(world, type, at, full, firelord ? reduced : normalFewer, spread, spread, spread, speed);
    }

    private void hurt(ServerPlayerEntity player, boolean spirit) {
        if (!spirit) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 80, 1, false, true, true));
            elements.applyToPlayer(player, FireElement.ASHES, false);
            damage.hit(MapHazardDamage.Hazard.ASH_SKELETON, player, 100);
            return;
        }
        elements.applyToPlayer(player, FireElement.SPIRIT, false);
        var resistance = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
        if (resistance != null) resistance.addTemporaryModifier(SPIRIT_CONTACT);
        try {
            damage.hit(MapHazardDamage.Hazard.SPIRIT_ARCHER, player, 50);
        } finally {
            if (resistance != null) resistance.removeModifier(SPIRIT_CONTACT.id());
        }
    }

    private final class Arrow {
        final boolean spirit;
        final float pitch;
        Vec3d at;
        float yaw;
        int age, weave;

        Arrow(Vec3d at, float yaw, float pitch, boolean spirit) {
            this.at = at;
            this.yaw = yaw;
            this.pitch = pitch;
            this.spirit = spirit;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            ++age;
            var start = at;
            var forward = FunctionLaserEffects.forward(yaw, pitch);
            var stride = forward.multiply(0.5);
            for (int step = 0; step < (spirit ? 2 : 3); step++) {
                if (firelord && shelter.test(at.subtract(0, 1.5, 0), spirit ? 50 : 100)) return true;
                at = at.add(stride);
                var impact = at.subtract(0, 1.5, 0);
                if (firelord && shelter.test(impact, spirit ? 50 : 100)) return true;
                for (var player : active) {
                    if (eligible(player) && player.squaredDistanceTo(impact) <= 0.8 * 0.8) hurt(player, spirit);
                }
            }
            if (spirit) {
                turn();
                spiritTrail(start, forward);
                return age >= 40;
            }
            ashTrail(start, forward);
            return age >= 20;
        }

        private void turn() {
            switch (++weave) {
                case 1, 4, 5 -> yaw = MathHelper.wrapDegrees(yaw - 40);
                case 2, 3, 6, 7 -> yaw = MathHelper.wrapDegrees(yaw + 40);
                case 8 -> yaw = MathHelper.wrapDegrees(yaw - 80);
                case 9 -> weave = 1;
                default -> { }
            }
        }

        private void spiritTrail(Vec3d start, Vec3d forward) {
            for (double offset : new double[]{0, -0.5}) {
                var point = start.add(forward.multiply(offset));
                particle(SPIRIT_DUST, point, 3, offset == 0 ? 3 : -1, 1, 0, 0);
                if (firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, SPIRIT_DUST, point, -1, 1, 0);
            }
            for (double offset : new double[]{-0.25, -0.75}) {
                var point = start.add(forward.multiply(offset));
                particle(ParticleTypes.SCULK_SOUL, point, 1, -1,
                        firelord && world.getRandom().nextBoolean() ? 1 : -1, 0, 0);
            }
        }

        private void ashTrail(Vec3d start, Vec3d forward) {
            for (int index = 0; index < 3; index++) {
                var point = start.subtract(forward.multiply(index * 0.5));
                particle(ASH_DUST, point, 1, index == 0 ? 1 : -1,
                        firelord && world.getRandom().nextBoolean() ? 1 : -1, 0, 0);
            }
            for (int index = 0; index < 3; index++) {
                particle(ParticleTypes.ASH, start.subtract(forward.multiply(index * 0.5)), 10, -1, 5, 0.1, 0.1);
            }
        }
    }
}
