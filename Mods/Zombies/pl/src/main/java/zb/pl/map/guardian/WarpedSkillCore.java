package zb.pl.map.guardian;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.FloatingHealth;
import zb.pl.mob.MobHealthView;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.GunModule;

/** Invisible gun and knife target used by the Warped Guardian's destructible projectiles. */
final class WarpedSkillCore {
    private final SlimeEntity body;
    private final FloatingHealth bar;
    private final GunModule guns;
    private final int maximum;
    private final Consumer<Entity> remove;

    WarpedSkillCore(ServerWorld world, GunModule guns, Vec3d at, int size, Text name, int maximum, double labelHeight,
                    IntSupplier health, GunModule.Target onHit, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.guns = guns;
        this.remove = remove;
        this.maximum = maximum;
        body = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
        body.setSize(size, true);
        body.setPosition(at);
        body.setAiDisabled(true);
        body.setSilent(true);
        body.setNoGravity(true);
        body.setInvulnerable(true);
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, false, false));
        body.setPersistent();
        ActorVisibility.setCombatName(body, name);
        body.addCommandTag("cantpuncher");
        MobHealthView.sync(body, maximum, maximum);
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        GravityVortices.anchor(body, true);
        spawn.accept(body);
        bar = new FloatingHealth(world, body, 30, maximum, labelHeight, 5, 5, GuardianEncounter.TAG, spawn);
        bar.tick(maximum);
        guns.track(body, onHit, maximum, null, false, health);
    }

    SlimeEntity body() { return body; }
    boolean alive() { return body.isAlive() && !body.isRemoved(); }
    void tick(int health) { syncHealth(health); bar.tick(health); }
    void syncHealth(int health) { MobHealthView.sync(body, health, maximum); }

    int damage(ServerPlayerEntity player, CombatStrike strike, EntityHitResult contact, int heatMultiplier) {
        bar.damage();
        if (strike == null) return 60;
        boolean critical = strike.isGun() && GunModule.criticalHit(contact);
        if (strike.isGun()) guns.recordCombatHit(player, critical);
        return strike.healthDamage(heatMultiplier, critical, 100);
    }

    void discard() {
        guns.untrack(body);
        remove.accept(bar.entity());
        remove.accept(body);
    }
}
