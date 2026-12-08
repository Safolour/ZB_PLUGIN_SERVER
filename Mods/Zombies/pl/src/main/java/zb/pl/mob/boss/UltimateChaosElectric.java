package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** R20 electric casts and independent travelling bursts. */
public final class UltimateChaosElectric {
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> meleeDamage;
    private final ObjIntConsumer<ServerPlayerEntity> genericDamage;
    private final List<Ray> rays = new ArrayList<>();

    public UltimateChaosElectric(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> meleeDamage,
                                 ObjIntConsumer<ServerPlayerEntity> genericDamage) {
        this.world = world;
        this.meleeDamage = meleeDamage;
        this.genericDamage = genericDamage;
    }

    void start(ZombieEntity caster, boolean focused) {
        var at = caster.getPos();
        if (focused) {
            for (float offset : new float[]{0, 15, -15}) rays.add(new Ray(at, caster.getYaw() + offset, true));
        } else {
            for (int yaw = 0; yaw < 360; yaw += 45) rays.add(new Ray(at, yaw, false));
        }
        chaosParticle(ParticleTypes.FLASH, at.add(0, 1, 0), 0, 0, 0);
        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 1, 2);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1, 1);
    }

    boolean tickCast(ZombieEntity caster, int age, boolean focused) {
        switch (age) {
            case 1 -> {
                UltimateChaos.outline(world, caster, Formatting.AQUA);
                caster.setGlowing(true);
                caster.setAiDisabled(true);
            }
            case 3 -> UltimateChaos.outline(world, caster, Formatting.WHITE);
            case 5 -> UltimateChaos.outline(world, caster, Formatting.AQUA);
            case 7 -> {
                UltimateChaos.clearOutline(world, caster);
                caster.setGlowing(false);
            }
            case 8 -> caster.setAiDisabled(false);
            default -> { }
        }
        if (focused ? age == 2 || age == 4 : age == 1 || age == 5 || age == 10 || age == 15) {
            chaosParticle(ParticleTypes.ENCHANTED_HIT, caster.getPos(), 50, 1, 0);
        }
        return age == (focused ? 35 : 15);
    }

    void staticPulse(Vec3d at, List<ServerPlayerEntity> active) {
        var flash = at.add(0, 1, 0);
        chaosParticle(ParticleTypes.ENCHANTED_HIT, flash, 30, 1, 0);
        chaosParticle(ParticleTypes.ELECTRIC_SPARK, flash, 30, 1, 0.5);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, flash, 1, 1, 0);
        sound(SoundEvents.ITEM_FLINTANDSTEEL_USE, at, 1.5f, 0);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1.5f, 1);
        for (var player : active) {
            if (!eligible(player) || player.squaredDistanceTo(at) > 9) continue;
            var feet = player.getPos();
            chaosParticle(ParticleTypes.FLASH, feet.add(0, 1, 0), 1, 0, 0);
            chaosParticle(ParticleTypes.END_ROD, feet.add(0, 1, 0), 10, 0.3, 0.1);
            sound(SoundEvents.ITEM_FLINTANDSTEEL_USE, feet, 2, 0);
            sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, feet, 2, 1);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1, false, true, true));
            meleeDamage.accept(player, 20);
        }
    }

    public void tick(List<ServerPlayerEntity> active) { rays.removeIf(ray -> ray.tick(active)); }

    public void clear() { rays.clear(); }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void chaosParticle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Ray {
        private final long bornTick;
        private final Vec3d forward;
        private final boolean focused;
        private Vec3d at;
        private int age;

        Ray(Vec3d at, float yaw, boolean focused) {
            this.at = at;
            bornTick = world.getTime();
            forward = FunctionLaserEffects.forward(yaw, 0);
            this.focused = focused;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (world.getTime() == bornTick) return false;
            if (focused ? age >= 4 && (age % 7 == 4 || age % 7 == 6) : age >= 5 && age % 5 == 0) {
                var soundSource = at;
                at = at.add(forward);
                emit();
                sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, soundSource, 1, 1);
                for (var player : active) {
                    if (eligible(player) && player.squaredDistanceTo(at) <= 4) genericDamage.accept(player, 60);
                }
            }
            return ++age >= (focused ? 35 : 16);
        }

        private void emit() {
            PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 5, -1, 0.3, 1.5, 0.3, 0);
            for (int point = 0; point <= 40; point++) {
                int tenth = point % 10;
                double depth = Math.min(tenth, 10 - tenth) / 10.0;
                var position = at.add(0, point / 10.0, 0).add(forward.multiply(depth));
                if (point % 6 == 4) PlParticles.mapCue(world, ParticleTypes.BUBBLE_POP, position, 2, 0.05, 0.05, 0.05, 0);
                else PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, position, 2, point % 2 == 0 ? 2 : -1,
                        0.05, 0.05, 0.05, 0);
            }
        }
    }
}
