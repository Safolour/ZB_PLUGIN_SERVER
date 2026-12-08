package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The throw keeps its own clock and a fixed trajectory independently of the Titan's other skills. */
final class TitanSword {
    private static final int THROW = 40, RECOVER = 60;
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final List<Flight> flights = new ArrayList<>();
    private int age = -1;

    TitanSword(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    boolean casting() { return age >= 0; }

    boolean charging() { return casting() && age < THROW; }

    void start(OriginFighter titan) {
        age = 0;
        var stack = Items.DIAMOND_SWORD.getDefaultStack();
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        titan.body.equipStack(EquipmentSlot.MAINHAND, stack);
        titan.body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, THROW, 0, false, false));
    }

    /** Glow changes on the throw and at the end of the recovery period. */
    boolean tickCast(OriginFighter titan) {
        if (++age == THROW) {
            var feet = titan.body.getPos();
            float yaw = titan.body.getYaw();
            var facing = FunctionLaserEffects.forward(yaw, 0);
            var up = FunctionLaserEffects.forward(yaw, -90);
            var right = facing.crossProduct(up);
            var hand = feet.add(right.multiply(3)).add(up.multiply(6.208152)).add(facing.multiply(3.3));
            flights.add(new Flight(hand, titan.name));
            effects.sound(SoundEvents.ITEM_TRIDENT_THROW.value(), feet, 3, 0);
            titan.body.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            titan.body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, RECOVER - THROW, 3, false, false));
            return true;
        }
        if (age == RECOVER) {
            age = -1;
            return true;
        }
        return false;
    }

    void tickFlights(List<ServerPlayerEntity> active) { flights.removeIf(flight -> flight.tick(active)); }

    void clear(OriginFighter titan) {
        int ownSlow = charging() ? 0 : 3;
        if (casting()) titan.body.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        var slow = titan.body.getStatusEffect(StatusEffects.SLOWNESS);
        if (casting() && slow != null && slow.getAmplifier() == ownSlow && !slow.shouldShowParticles()) {
            titan.body.removeStatusEffect(StatusEffects.SLOWNESS);
        }
        age = -1;
        flights.forEach(flight -> effects.remove(flight.model));
        flights.clear();
    }

    private final class Flight {
        private final ItemDisplayEntity model;
        private final Text cause;
        private Vec3d at;
        private Vec3d forward;
        private int age;

        Flight(Vec3d hand, Text name) {
            at = hand;
            cause = Text.translatable("zb.zombie.name.using", name, Text.translatable("zb.zombie.name.diamondsword"));
            model = effects.itemDisplay(hand, Items.DIAMOND_SWORD.getDefaultStack(), null);
            model.setGlowing(true);
            var pose = (DisplayTransform) model;
            pose.zb$glow(0x00ffff);
            pose.zb$transform(new AffineTransformation(null, new Quaternionf(0, 0, 0.90331215f, 0.4289839f), new Vector3f(4), null));
            effects.add(model);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (++age >= 100 || model.isRemoved()) return remove();
            if (age == 1) {
                var target = OriginTargeting.nearest(active, at, 80);
                if (target == null) return remove();
                var aim = OriginTargeting.Rotation.facing(at, target.getPos());
                forward = FunctionLaserEffects.forward(aim.yaw(), aim.pitch());
                at = at.add(0, 1.5, 0);
                model.setYaw(MathHelper.wrapDegrees(aim.yaw() + 90));
                model.setPosition(at);
                return false;
            }
            at = at.add(forward);
            model.setPosition(at);
            if (world.getBlockState(BlockPos.ofFloored(at)).isAir()) return false;
            effects.sound(SoundEvents.BLOCK_ANVIL_LAND, at, 2, 0);
            effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
            PlParticles.otherLevelsWithin(world, ParticleTypes.EXPLOSION_EMITTER, at, 80, 1, 1, 0, 0, 0, 0);
            effects.light(at, 2, false);
            for (var player : active) if (player.squaredDistanceTo(at) <= 25) damage.hit(player, 250, cause);
            return remove();
        }

        private boolean remove() {
            effects.remove(model);
            return true;
        }
    }
}
