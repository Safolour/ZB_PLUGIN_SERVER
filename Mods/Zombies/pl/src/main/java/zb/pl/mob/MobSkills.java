package zb.pl.mob;

import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** Per-enemy skills used by the early waves. Only the owning mob ticks these counters. */
final class MobSkills {
    private static final BlockStateParticleEffect IRON = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.getDefaultState());
    private final MobSpec spec;
    private final MapHazardDamage.Router damage;
    private int smokeTicks = -1;
    private int chargeTicks;
    private int charges;
    private int angerTicks;
    private int staticTicks;
    private int throwTime;
    private int giantAttack;

    MobSkills(MobSpec spec, MapHazardDamage.Router damage) {
        this.spec = spec;
        this.damage = damage;
    }

    void hit(ServerWorld world, ZombieEntity mob, BomberCharges bombs) {
        if (spec.kind == MobSpec.Kind.TNT_BURST) {
            sound(world, mob, SoundEvents.ENTITY_TNT_PRIMED, 1.5f, 1);
            PlParticles.otherLevels(world, ParticleTypes.SMOKE, mob.getPos().add(0, 1.2, 0), 10, -1, 0.1);
            return;
        }
        if (spec.kind != MobSpec.Kind.AUTOMATION) return;
        sound(world, mob, SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1.5f, 1);
        var at = mob.getPos().add(0, 1.2, 0);
        PlParticles.otherLevels(world, IRON, at, 20, -1, 0.2, 0.5, 0.2, 0);
        int health = Math.round(mob.getHealth() * 10);
        int maximum = Math.round(mob.getMaxHealth() * 10);
        if (health * 100 / maximum <= 50) {
            if (smokeTicks < 0) smokeTicks = 0;
            PlParticles.otherLevels(world, ParticleTypes.LAVA, at, 1, -1, 0.1);
        }
    }

    void death(ServerWorld world, ZombieEntity mob, List<ServerPlayerEntity> active, BomberCharges bombs) {
        if (spec.kind == MobSpec.Kind.TNT_BURST) bombs.burst(mob);
        if (spec.kind != MobSpec.Kind.AUTOMATION) return;
        if (smokeTicks >= 60) explode(world, mob, active);
        sound(world, mob, SoundEvents.ENTITY_IRON_GOLEM_DEATH, 1.5f, 1);
    }

    void tick(ServerWorld world, ZombieEntity mob, List<ServerPlayerEntity> active, BomberCharges bombs) {
        switch (spec.kind) {
            case RESEARCHER -> {
                if (active.stream().anyMatch(player -> player.squaredDistanceTo(mob) <= 9)) {
                    mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false, false));
                }
            }
            case AUTOMATION -> {
                if (smokeTicks >= 0) tickSmoke(world, mob, active);
            }
            case EMPOWERED -> tickEmpowered(world, mob, 600, 3, true);
            case SUPER_EMPOWERED -> tickEmpowered(world, mob, 300, 4, true);
            case CHAOS -> {
                if (charges <= 5) {
                    tickEmpowered(world, mob, 150, 5, false);
                    tickStatic(world, mob, active);
                }
            }
            case TNT_THROW -> tickThrow(mob, active, bombs);
            case GIANT -> tickGiant(mob, active);
            case NORMAL, TNT_BURST, ULTIMATE_CHAOS -> { }
        }
    }

    private void tickSmoke(ServerWorld world, ZombieEntity mob, List<ServerPlayerEntity> active) {
        PlParticles.otherLevels(world, ParticleTypes.SMOKE, mob.getPos().add(0, 1.2, 0), 2, -1, 0.1);
        int tick = ++smokeTicks;
        if (tick == 60) mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 255, false, false));
        switch (tick) {
            case 60, 65, 70, 74, 77, 79 -> sound(world, mob, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.5f, 2);
            case 80 -> explode(world, mob, active);
            default -> { }
        }
    }

    private void explode(ServerWorld world, ZombieEntity mob, List<ServerPlayerEntity> active) {
        var feet = mob.getPos();
        for (var player : active) {
            if (eligible(player) && player.squaredDistanceTo(feet) <= 9) damage.hit(MapHazardDamage.Hazard.AUTOMATION_EXPLOSION, player, 80);
        }
        sound(world, mob, SoundEvents.BLOCK_END_GATEWAY_SPAWN, 1.5f, 1);
        var at = feet.add(0, 1.2, 0);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, at, 5, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at, 10, -1, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 3, -1, 0);
        mob.discard();
    }

    private void tickEmpowered(ServerWorld world, ZombieEntity mob, int chargeInterval, int maxBuffs, boolean passiveAnger) {
        if (charges > maxBuffs) return;
        if (++chargeTicks >= chargeInterval) {
            chargeTicks = 1;
            if (++charges <= maxBuffs) charge(world, mob, passiveAnger);
        }
        if (passiveAnger && ++angerTicks == 10) {
            PlParticles.otherLevels(world, ParticleTypes.ANGRY_VILLAGER, mob.getPos().add(0, 2, 0), 1, -1, 0);
            angerTicks = 0;
        }
    }

    private void charge(ServerWorld world, ZombieEntity mob, boolean reducedVisible) {
        PlParticles.otherLevels(world, ParticleTypes.ANGRY_VILLAGER, mob.getPos().add(0, 1, 0), 20, reducedVisible ? 20 : -1, 0.3, 0.3, 0.3, 0);
        sound(world, mob, SoundEvent.of(Identifier.ofVanilla("entity.wolf.growl")), 2, 1);
        var speed = mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null) {
            int hundredths = (int) Math.round(speed.getBaseValue() * 100);
            speed.setBaseValue((hundredths + hundredths / 10) * 0.01);
        }
        var attack = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attack != null) {
            double base = attack.getBaseValue();
            attack.setBaseValue((MathHelper.floor(base * 1000) + MathHelper.floor(base * 100)) * 0.001);
        }
    }

    private void tickGiant(ZombieEntity mob, List<ServerPlayerEntity> active) {
        if (++giantAttack < 11) return;
        giantAttack = 0;
        if (mob.getTarget() instanceof ServerPlayerEntity player && active.contains(player)
                && eligible(player) && player.squaredDistanceTo(mob) <= 25) damage.hit(MapHazardDamage.Hazard.GIANT_MELEE, player, 180);
    }

    private void tickThrow(ZombieEntity mob, List<ServerPlayerEntity> active, BomberCharges bombs) {
        if (!(mob.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)) return;
        double squared = target.squaredDistanceTo(mob);
        if (squared > 144) return;
        if (squared <= 100) mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false, false));
        throwTime++;
        if (squared <= 81) throwTime++;
        if (squared <= 36) throwTime++;
        if (squared <= 9) throwTime++;
        if (throwTime >= 80) {
            bombs.throwAt(mob, target);
            throwTime = 0;
        }
    }

    private void tickStatic(ServerWorld world, ZombieEntity mob, List<ServerPlayerEntity> players) {
        boolean nearby = players.stream().anyMatch(player -> eligible(player) && player.squaredDistanceTo(mob) <= 25);
        if (!nearby) {
            if (staticTicks > 0) staticTicks--;
            return;
        }
        if (++staticTicks < 80) return;
        staticTicks = 1;
        var at = mob.getPos().add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 10, -1, 0.3, 0.3, 0.3, 0.1);
        sound(world, mob, SoundEvents.ITEM_FLINTANDSTEEL_USE, 2, 0);
        sound(world, mob, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, 2, 1);
        for (var player : players) {
            if (eligible(player) && player.squaredDistanceTo(mob) <= 6.25) damage.hit(MapHazardDamage.Hazard.CHAOS_STATIC, player, 40);
        }
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private static void sound(ServerWorld world, ZombieEntity mob, SoundEvent sound, float volume, float pitch) {
        ArenaSound.at(world, mob.getPos(), sound, SoundCategory.RECORDS, volume, pitch);
    }
}
