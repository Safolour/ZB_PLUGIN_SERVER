package zb.pl.map.origin;

import java.util.Objects;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ActorVisibility;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.mob.CreationGear;
import zb.pl.presentation.FloatingHealth;
import zb.pl.weapon.GravityVortices;

/** Holds the combat values independently of the vanilla body and keeps the original segmented bar. */
final class OriginFighter {
    static final int ORIGIN_HEALTH = 90_000, TITAN_HEALTH = 75_000;
    private static final EntityAttributeModifier SKILL_MELEE_ONLY = new EntityAttributeModifier(
            Identifier.of("zb_pl", "r70_skill_melee_only"), -1024, EntityAttributeModifier.Operation.ADD_VALUE);
    final ZombieEntity body;
    final Text name;
    final int maxHealth;
    final OriginEffects effects;
    final FloatingHealth bar;
    final CombatArmor armor;
    int health;
    boolean exposed, tracked;

    OriginFighter(ServerWorld world, OriginEffects effects, CreationGear equipment, boolean titan) {
        this.effects = effects;
        maxHealth = titan ? TITAN_HEALTH : ORIGIN_HEALTH;
        health = maxHealth;
        armor = new CombatArmor(80, titan ? CombatArmor.CutProfile.STANDARD : CombatArmor.CutProfile.REINFORCED);
        name = Text.translatable("zb.zombie.name.creation." + (titan ? "titan" : "origin"));
        body = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        GravityVortices.anchor(body, true);
        body.setPosition(new Vec3d(300.5, 73, 150.5));
        ActorVisibility.setCombatName(body, name);
        body.setPersistent();
        body.setCanPickUpLoot(false);
        MobHealthView.sync(body, health, maxHealth);
        var attack = body.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        attack.setBaseValue(0);
        attack.addTemporaryModifier(SKILL_MELEE_ONLY);
        body.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(titan ? 0.29 : 0.33);
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        body.getAttributeInstance(EntityAttributes.SAFE_FALL_DISTANCE).setBaseValue(10);
        if (titan) body.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(6);
        equipment.equip(body, titan ? "creation/titan/0" : "creation/origin/0");
        body.addCommandTag(titan ? "zb.pl.origin_titan" : "zb.pl.origin_body");
        body.addCommandTag("zb.pl.debug_clear_mob");
        effects.add(body);
        var fill = titan ? FloatingHealth.Fill.CEILING : FloatingHealth.Fill.STRICT_THRESHOLD;
        bar = FloatingHealth.authoredTrail(world, body, titan ? 120 : 15, maxHealth,
                titan ? 13 : 2, 20, 2, OriginEffects.TAG, effects::add, fill);
        hide();
    }

    void hide() {
        exposed = false;
        ActorVisibility.hide(body);
        body.setAiDisabled(true);
        body.setNoGravity(true);
        body.setInvulnerable(true);
        body.setVelocity(Vec3d.ZERO);
        bar.entity().setCustomNameVisible(false);
    }

    void show(Vec3d at, float yaw) {
        move(at, yaw);
        exposed = true;
        ActorVisibility.reveal(body);
        body.setAiDisabled(false);
        body.setNoGravity(false);
        body.setInvulnerable(true);
        bar.entity().setCustomNameVisible(true);
    }

    void move(Vec3d at, float yaw) {
        body.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
        body.setHeadYaw(yaw);
        body.setBodyYaw(yaw);
        body.setVelocity(Vec3d.ZERO);
        body.fallDistance = 0;
    }

    void syncHealth() { MobHealthView.sync(body, health, maxHealth); }

    void tick() { bar.tick(health); }

    void restoreFinalHealthBar() { bar.reset(health, FloatingHealth.Fill.FLOOR); }

    void heal(int amount) {
        int healed = Math.min(maxHealth, health + amount);
        if (healed == health) return;
        health = healed;
        syncHealth();
        bar.updateHealth(health);
    }

    void remove() {
        effects.remove(bar.entity());
        effects.remove(body);
    }
}
