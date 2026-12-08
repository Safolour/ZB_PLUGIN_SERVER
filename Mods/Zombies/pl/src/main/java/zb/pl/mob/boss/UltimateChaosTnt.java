package zb.pl.mob.boss;

import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Controls the boss's hand, warning and cast clock. The room owns shots after launch. */
final class UltimateChaosTnt {
    private final ServerWorld world;
    private final ZombieEntity body;
    private final UltimateChaos.Charges charges;

    UltimateChaosTnt(ServerWorld world, ZombieEntity body, UltimateChaos.Charges charges) {
        this.world = world;
        this.body = body;
        this.charges = charges;
    }

    boolean tick(int age, List<ServerPlayerEntity> active, boolean aimed) {
        if (age == 1) {
            body.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.TNT));
            sound(SoundEvents.ENTITY_SNIFFER_DROP_SEED, 0);
        }
        if (age == 20) {
            if (aimed) {
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, -1, 2, false, false, false));
                sound(SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE.value(), 1);
            }
            UltimateChaos.outline(world, body, Formatting.AQUA);
            body.setGlowing(true);
        }
        if (aimed) tickAim(age, active);
        else if (age >= 20 && age <= 30) {
            charges.scatter(body);
            if (age == 30) {
                endWindup();
                body.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }
        if (age != (aimed ? 100 : 80)) return false;
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        body.equipStack(EquipmentSlot.MAINHAND, sword);
        return true;
    }

    private void tickAim(int age, List<ServerPlayerEntity> active) {
        if (age < 20 || age > 50) return;
        if (age == 50) {
            body.removeStatusEffect(StatusEffects.SLOWNESS);
            body.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        var target = body.getTarget() instanceof ServerPlayerEntity player && active.contains(player) && !player.isSpectator()
                ? player : null;
        if (target != null) aimWarning(target);
        if (age == 50) {
            endWindup();
            charges.throwAimed(body, target);
        }
    }

    private void endWindup() {
        UltimateChaos.clearOutline(world, body);
        body.setGlowing(false);
    }

    private void aimWarning(ServerPlayerEntity target) {
        var source = body.getPos();
        var delta = target.getPos().subtract(source);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        var stride = FunctionLaserEffects.forward(yaw, 0).multiply(0.5);
        for (int step = 0; step <= 80; step++) {
            var sample = source.add(stride.multiply(step));
            spark(sample.add(0, 0.1, 0), -1);
            if (target.squaredDistanceTo(sample) <= 2.25) break;
        }
        var at = target.getPos();
        for (int point = 0; point <= 25; point++) {
            double radians = point * Math.TAU / 25;
            double x = Math.round(-80 * Math.sin(radians)) / 100.0;
            double z = Math.round(-80 * Math.cos(radians)) / 100.0;
            spark(at.add(x, 0, z), 1);
        }
    }

    private void spark(Vec3d at, int fewer) {
        PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at, 1, fewer, 10_000);
    }

    private void sound(SoundEvent event, float pitch) {
        ArenaSound.at(world, body.getPos(), event, SoundCategory.RECORDS, 2, pitch);
    }
}
