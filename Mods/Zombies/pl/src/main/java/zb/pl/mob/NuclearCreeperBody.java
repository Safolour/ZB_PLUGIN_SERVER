package zb.pl.mob;

import java.util.List;
import java.util.function.Consumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.CreeperCharge;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.FloatingHealth;
import zb.pl.presentation.ParticleAudience;
import zb.pl.weapon.FunctionLaserEffects;

/** The nuclear creeper's body, floating health and local effects. Encounter code supplies movement and detonation. */
public final class NuclearCreeperBody {
    private static final DustColorTransitionParticleEffect FADING = new DustColorTransitionParticleEffect(0xffffff00, 0xff000000, 1);
    private static final DustColorTransitionParticleEffect GLOWING = new DustColorTransitionParticleEffect(0xff000000, 0xffffff00, 1);
    private final ServerWorld world;
    private final CreeperEntity entity;
    private final ParticleAudience particles;
    private final BossHealth health;
    private final FloatingHealth bar;
    private int age;
    private boolean powered;

    public NuclearCreeperBody(ServerWorld world, CreeperEntity entity, int maximum, Text name,
                              ParticleAudience particles, String barTag, Consumer<Entity> spawnVisual) {
        this.world = world;
        this.entity = entity;
        this.particles = particles;
        this.health = new BossHealth(maximum);
        syncHealth();
        entity.setAiDisabled(true);
        entity.setInvulnerable(true);
        ActorVisibility.setCombatName(entity, name);
        bar = FloatingHealth.authoredThresholds(world, entity, 15, maximum, 2, 5, 5, barTag, spawnVisual);
    }

    public int health() { return health.current(); }
    public Entity label() { return bar.entity(); }
    public boolean depleted() { return health.depleted(); }
    public void loseHealth(int amount) {
        health.damage(amount);
        syncHealth();
    }

    private void syncHealth() {
        MobHealthView.sync(entity, health.current(), health.maximum());
    }

    public void hit(ServerPlayerEntity player, int amount, boolean ranged) {
        loseHealth(amount);
        bar.damage(health.current());
        if (depleted()) return;
        var feet = entity.getPos();
        full(ParticleTypes.FLASH, feet.add(0, 1, 0), 1, 0);
        full(ParticleTypes.FIREWORK, feet.add(0, 1, 0), 2, 0.1);
        sound(SoundEvents.ENTITY_PLAYER_HURT, feet);
        sound(SoundEvents.ENTITY_CREEPER_HURT, feet);
        sound(SoundEvents.ENTITY_CREEPER_PRIMED, feet);
        if (ranged) slow(player);
    }

    /** Returns the original charge-toggle tick, which an encounter can use as a cadence. */
    public boolean tick(Vec3d at, List<ServerPlayerEntity> nearby) {
        for (var player : nearby) {
            if (player.isAlive() && !player.isSpectator() && player.squaredDistanceTo(at) <= 4) slow(player);
        }
        bar.tick(health());
        float yaw = age * 4f;
        full(ParticleTypes.END_ROD, at.add(FunctionLaserEffects.localOffset(yaw, 0, 0.1, 2)), 1, 0);
        full(ParticleTypes.END_ROD, at.add(FunctionLaserEffects.localOffset(yaw, 0, 0.1, -2)), 1, 0);
        full(GLOWING, at.add(FunctionLaserEffects.localOffset(yaw, 0, 1.5, 0.5, 0)), 1, 0);
        full(GLOWING, at.add(FunctionLaserEffects.localOffset(yaw, 0, -1.5, 0.5, 0)), 1, 0);
        if (age > 0) pulse(at);
        if (++age % 21 != 0) return false;
        entity.getDataTracker().set(CreeperCharge.zb$charged(), powered = !powered);
        sound(SoundEvents.ENTITY_CREEPER_HURT, at);
        return true;
    }

    public void pulse(Vec3d at) { full(age % 21 <= 10 ? FADING : GLOWING, at.add(0, 2, 0), 1, 0); }

    private static void slow(ServerPlayerEntity player) {
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 4));
    }

    private void sound(SoundEvent effect, Vec3d feet) {
        ArenaSound.at(world, feet, effect, SoundCategory.RECORDS, 2, 1);
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double speed) {
        particles.otherLevels(world, effect, at, count, -1, speed);
    }
}
