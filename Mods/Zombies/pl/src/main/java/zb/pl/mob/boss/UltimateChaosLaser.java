package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** R20 cast, four gathering motes, and the eleven independent travelling laser pulses. */
final class UltimateChaosLaser {
    private static final double[] SPIRAL_X = {0, -.19, -.3, -.26, -.1, .1, .26, .3, .19, 0};
    private static final double[] SPIRAL_Y = {-.3, -.23, -.05, .15, .28, .28, .15, -.05, -.23, -.3};
    private final ServerWorld world;
    private final ZombieEntity body;
    private final ObjIntConsumer<ServerPlayerEntity> meleeDamage;
    private final List<Pulse> pulses = new ArrayList<>();
    private List<Mote> motes = List.of();
    private Vec3d emitter;
    private float beamYaw;
    private long emitterTick, chargeTick;
    private int emitterAge, chargeAge;

    UltimateChaosLaser(ServerWorld world, ZombieEntity body, ObjIntConsumer<ServerPlayerEntity> meleeDamage) {
        this.world = world;
        this.body = body;
        this.meleeDamage = meleeDamage;
    }

    void start() {
        var feet = body.getPos();
        var orientation = new Rotation(body.getYaw(), body.getPitch());
        body.getNavigation().stop();
        body.setAiDisabled(true);
        body.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        particle(ParticleTypes.END_ROD, orientation.offset(feet, 0, 1.2, 0.5), 5, 0, 0.05);
        sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, feet, 2, 1);
        recoil();
        motes = List.of(new Mote(orientation.offset(feet, 1, 1.4, 0.5)),
                new Mote(orientation.offset(feet, 0, 2.4, 0.5)),
                new Mote(orientation.offset(feet, -1.4, 1.2, 0.5)),
                new Mote(orientation.offset(feet, 0, 0.4, 0.5)));
        chargeAge = 0;
        chargeTick = world.getTime();
    }

    boolean tickCast(int age) {
        var at = body.getPos();
        var orientation = new Rotation(body.getYaw(), body.getPitch());
        if ((age <= 21 && age % 3 == 0) || (age >= 35 && age <= 75 && (age - 35) % 4 == 0)) recoil();
        switch (age) {
            case 1 -> body.setGlowing(true);
            case 3 -> UltimateChaos.outline(world, body, Formatting.RED);
            case 30 -> {
                UltimateChaos.clearOutline(world, body);
                body.setGlowing(false);
            }
            case 35 -> {
                sound(SoundEvents.ENTITY_WITHER_SPAWN, at, 1, 0);
                sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, at, 1, 1);
                sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, at, 1, 1);
                emitter = orientation.offset(at, 0, 1.4, 0.5);
                beamYaw = orientation.yaw;
                emitterAge = 0;
                emitterTick = world.getTime();
            }
            case 112 -> {
                var sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
                body.equipStack(EquipmentSlot.MAINHAND, sword);
                return true;
            }
            default -> { }
        }
        return false;
    }

    void tickEffects(List<ServerPlayerEntity> active) {
        if (!motes.isEmpty() && world.getTime() != chargeTick) tickMotes();
        if (emitter != null && world.getTime() != emitterTick) {
            if (++emitterAge % 6 == 1) {
                flash(emitter);
                pulses.add(new Pulse(emitter, beamYaw));
            }
            if (emitterAge == 62) emitter = null;
        }
        pulses.removeIf(pulse -> pulse.advance(active));
    }

    private void recoil() {
        var at = body.getPos();
        float yaw = body.getYaw();
        Vec3d back = FunctionLaserEffects.forward(yaw, 0).negate();
        var step = at.add(back.multiply(0.08));
        if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(step.add(back))))) return;
        body.refreshPositionAndAngles(step.x, step.y, step.z, yaw, 0);
    }

    private void tickMotes() {
        if (++chargeAge == 30) {
            motes = List.of();
            return;
        }
        for (int i = 0; i < motes.size(); i++) {
            var mote = motes.get(i);
            for (var effect : List.of(ParticleTypes.ENCHANTED_HIT, ParticleTypes.BUBBLE_POP, ParticleTypes.ELECTRIC_SPARK)) {
                particle(effect, mote.at, 0, 0, 0);
            }
            if (i == 0 && chargeAge == 25) {
                PlParticles.otherLevels(world, ParticleTypes.SONIC_BOOM, mote.at, 0, 0, 0);
            }
            var next = mote.at.add(mote.rotation.forward().multiply(0.07));
            var target = motes.get(Math.floorMod(i - 1, motes.size()));
            mote.at = next;
            mote.rotation = Rotation.face(next, target.at);
        }
    }

    private void flash(Vec3d at) {
        particle(ParticleTypes.FLASH, at, 0, 0, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 0, 0, 0);
        particle(ParticleTypes.LAVA, at, 2, 0, 0);
        particle(ParticleTypes.END_ROD, at, 2, 0, 0.09);
        sound(SoundEvents.ENTITY_WITHER_SKELETON_HURT, at, 1, 0);
        sound(SoundEvents.BLOCK_CHORUS_FLOWER_DEATH, at, 1, 1);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    void clear() {
        emitter = null;
        motes = List.of();
        pulses.clear();
    }

    private final class Pulse {
        private final Rotation rotation;
        private final long born;
        private Vec3d at;
        private int age;

        Pulse(Vec3d at, float yaw) {
            this.at = at;
            rotation = new Rotation(yaw, 0);
            born = world.getTime();
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (born == world.getTime()) return false;
            ++age;
            var forward = rotation.forward();
            draw(at, forward);
            for (double offset : new double[]{0, 1.5}) {
                var sample = at.add(forward.multiply(offset));
                for (var player : active) {
                    if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(sample) > 6.25) continue;
                    sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, sample, 1, 1);
                    sound(SoundEvents.ITEM_FLINTANDSTEEL_USE, sample, 1, 0);
                    meleeDamage.accept(player, 150);
                }
            }
            if (age % 3 == 1) sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1, 1);
            at = at.add(forward.multiply(3));
            return age >= 15;
        }

        private void draw(Vec3d center, Vec3d forward) {
            for (int i = 0; i <= 15; i++) {
                var at = center.add(forward.multiply(i / 5.0));
                if (i % 4 == 3) PlParticles.mapCue(world, ParticleTypes.DRIPPING_LAVA, at, 5, 0.03, 0.03, 0.03, 0);
                else PlParticles.otherLevels(world, ParticleTypes.DRIPPING_LAVA, at, 5, i % 4 == 1 ? 5 : -1,
                        0.03, 0.03, 0.03, 0);
            }
            var sparks = center.add(0, 0.1, 0);
            for (int i = 0; i <= 10; i++) {
                particle(ParticleTypes.ELECTRIC_SPARK, sparks.add(forward.multiply(i * 0.3)), 5, 0.05, 0.3);
            }
            for (double offset : new double[]{0, 1.5}) {
                spiral(ParticleTypes.FLAME, sparks.add(forward.multiply(offset)), 0.15, 1, 0.01);
            }
            for (int offset = 0; offset <= 2; offset++) spiral(ParticleTypes.BUBBLE_POP, center.add(forward.multiply(offset)), 0.2, 5, 0);
            for (int offset = 0; offset <= 2; offset++) {
                particle(ParticleTypes.ENCHANTED_HIT, center.add(forward.multiply(offset)), 10, 0.5, 0);
            }
        }

        private void spiral(ParticleEffect effect, Vec3d start, double stride, int count, double speed) {
            for (int index = 0; index < SPIRAL_X.length; index++) {
                var at = rotation.offset(start, SPIRAL_X[index], SPIRAL_Y[index], stride * index);
                particle(effect, at, count, 0, speed);
            }
        }
    }

    private static final class Mote {
        Vec3d at;
        Rotation rotation = new Rotation(0, 0);
        Mote(Vec3d at) { this.at = at; }
    }

    private record Rotation(float yaw, float pitch) {
        Vec3d forward() { return FunctionLaserEffects.forward(yaw, pitch); }

        Vec3d offset(Vec3d anchor, double x, double y, double depth) {
            var forward = forward();
            var up = FunctionLaserEffects.forward(yaw, pitch - 90);
            var left = forward.crossProduct(up).negate();
            return anchor.add(forward.multiply(depth).add(up.multiply(y)).add(left.multiply(x)));
        }

        static Rotation face(Vec3d from, Vec3d target) {
            var delta = target.subtract(from);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            return new Rotation(yaw, pitch);
        }
    }
}
