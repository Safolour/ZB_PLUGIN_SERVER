package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.economy.MatchEconomy;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.presentation.CombatFeedback;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.StatusEffectDuration;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.FloatingHealth;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** The real Eclipse hitbox flies one corridor with its four independently rotating shells. */
final class TitanEclipse {
    static final Text NAME = Text.translatable("zb.zombie.name.creation.titan.eclipse");
    private static final int PULSE_INTERVAL = 10, SLOW_AMPLIFIER = 1;
    private static final List<Item> SHELLS = List.of(Items.BLACK_CONCRETE, Items.BLACK_CONCRETE, Items.BLACK_STAINED_GLASS, Items.RED_STAINED_GLASS);
    private static final int[] YAW = {2, 3, 4, 5};
    private static final int[] PITCH = {2, -3, 5, -6};
    private final ServerWorld world;
    private final OriginEffects effects;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final Runnable failure;
    private final Consumer<UUID> kill;
    private final Consumer<Vec3d> deathRays;
    private final BiConsumer<ServerPlayerEntity, Text> eliminate;
    private final List<ItemDisplayEntity> shells = new ArrayList<>(4);
    private SlimeEntity body;
    private FloatingHealth bar;
    private CombatArmor armor;
    private int age, health;
    private long launchTick;
    private ZombieEntity slowOwner;

    TitanEclipse(ServerWorld world, OriginEffects effects, GunModule guns, MatchEconomy economy,
                 PowerupModule powerups, Consumer<UUID> kill, Runnable failure, Consumer<Vec3d> deathRays,
                 BiConsumer<ServerPlayerEntity, Text> eliminate) {
        this.world = world;
        this.effects = effects;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.kill = kill;
        this.failure = failure;
        this.deathRays = deathRays;
        this.eliminate = eliminate;
    }

    boolean active() { return body != null; }

    void beginSlow(OriginFighter titan) {
        slowOwner = titan.body;
        refreshSlow(60);
    }

    private void refreshSlow(int duration) {
        if (slowOwner != null && slowOwner.isAlive()) {
            slowOwner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, duration, SLOW_AMPLIFIER));
        }
    }

    void summon(OriginFighter titan) {
        if (active()) return;
        Vec3d feet = titan.body.getPos();
        Vec3d entry = feet.add(0, 7, 3);
        launchTick = world.getTime();
        health = 6000;
        body = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
        body.setSize(1, true);
        body.setPosition(entry);
        MobHealthView.sync(body, health, health);
        body.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.3);
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        ActorVisibility.setCombatName(body, NAME);
        body.setPersistent();
        body.setAiDisabled(true);
        body.setNoGravity(true);
        body.setSilent(true);
        body.setInvulnerable(true);
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, false, false, false));
        body.addCommandTag("zb.pl.titan_eclipse");
        body.addCommandTag("zb.pl.debug_clear_mob");
        effects.add(body);
        bar = FloatingHealth.authoredTrail(world, body, 120, 6000, 2, 20, 2,
                OriginEffects.TAG, effects::add, FloatingHealth.Fill.CEILING);
        for (int index = 0; index < SHELLS.size(); index++) {
            var shell = effects.itemDisplay(entry, SHELLS.get(index).getDefaultStack(), null);
            ((DisplayTransform) shell).zb$transform(new AffineTransformation(null, null,
                    new Vector3f(index < 2 ? 0 : 2.5f), null));
            if (index < 2) {
                shell.setGlowing(true);
                ((DisplayTransform) shell).zb$glow(0xff0000);
            }
            effects.add(shell);
            shells.add(shell);
        }
        body.addCommandTag("cantslow");
        body.addCommandTag("cantpuncher");
        GravityVortices.anchor(body, true);
        armor = new CombatArmor(75);
        guns.trackBoss(body, this::hit, 6000, armor, false, () -> health, GunModule.TargetShape.STANDARD);
        effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), feet, 3, 0);
        effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, feet, 3, 0);
        effects.sound(SoundEvents.ITEM_TOTEM_USE, feet, 3, 0);
        effects.sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, feet, 3, 0);
        effects.sound(SoundEvents.ENTITY_WITHER_SPAWN, entry, 10, 2);
        effects.sound(SoundEvents.ENTITY_ALLAY_HURT, entry, 10, 0);
    }

    void tick() {
        if (!active() || world.getTime() == launchTick) return;
        if (!body.isAlive()) {
            breakApart(body.getPos().subtract(0, 0, 1));
            clear();
            return;
        }
        ++age;
        if (age == 10 || age == 20 || age == 30) {
            body.setSize(age == 10 ? 2 : age == 20 ? 4 : 5, true);
            MobHealthView.sync(body, health, health);
            }
        var at = body.getPos().add(0, 0, age == 1 ? 1 : 0.14);
        body.setPosition(at);
        var visible = at.subtract(0, 0, 1);
        bar.tick(health);
        for (int index = 0; index < shells.size(); index++) {
            var shell = shells.get(index);
            shell.setPosition(visible);
            shell.setYaw(MathHelper.wrapDegrees(age * YAW[index]));
            shell.setPitch(Math.floorMod(age * PITCH[index] + 90, 180) - 90);
            if (age <= 30) {
                float scale = (float) (age * (index < 2 ? 0.1 : 0.12));
                ((DisplayTransform) shell).zb$transform(new AffineTransformation(null, null, new Vector3f(scale), null));
            }
        }
        if (at.z < 171 && world.getBlockState(BlockPos.ofFloored(at)).isOf(Blocks.AIR)) {
            if (age % PULSE_INTERVAL == 0) {
                effects.sound(SoundEvents.BLOCK_BEACON_POWER_SELECT, visible, 5, 0);
                refreshSlow(20);
            }
            return;
        }
        breakApart(visible);
        for (var player : effects.audience()) eliminate.accept(player, NAME);
        clear();
        failure.run();
    }

    boolean slash(ServerPlayerEntity player, net.minecraft.entity.Entity target) {
        if (!active() || target != body) return false;
        hit(player, null, null);
        return true;
    }

    private void hit(ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
        if (!active()) return;
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        health -= gun == null ? armor.reduce(60) : gun.healthDamage(armor, 100, critical, 100);
        MobHealthView.sync(body, health, 6_000);
        bar.damage(health);
        effects.sound(SoundEvents.ENTITY_WITHER_HURT, body.getPos(), 3, 2);
        if (gun != null && gun.isGun()) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255));
            guns.recordCombatHit(player, critical);
        }
        CombatFeedback.reward(economy, player, powerups.gold(gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
        if (health > 0) return;
        breakApart(body.getPos().subtract(0, 0, 1));
        if (player != null) {
            effects.audience().forEach(viewer -> viewer.sendMessage(Text.translatable("zb.zombie.killed", player.getDisplayName(), NAME), false));
            kill.accept(player.getUuid());
        }
        clear();
    }

    private void breakApart(Vec3d at) {
        burst(at);
        deathRays.accept(at);
    }

    private void burst(Vec3d at) {
        effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 10, 0);
        effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 10, 0);
        effects.sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, at, 10, 0);
        effects.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 10, 0);

    }

    private void clearSlow() {
        var owner = slowOwner;
        slowOwner = null;
        if (owner == null) return;
        var slow = owner.getStatusEffect(StatusEffects.SLOWNESS);
        if (slow == null) return;
        // The sword can temporarily cover the orb's effect with Slowness IV.
        if (orbSlow(slow)) {
            var hidden = ((StatusEffectDuration) slow).zb$hiddenEffect();
            owner.removeStatusEffect(StatusEffects.SLOWNESS);
            if (hidden != null) owner.addStatusEffect(hidden);
        } else {
            var parent = (StatusEffectDuration) slow;
            for (var hidden = parent.zb$hiddenEffect(); hidden != null; hidden = parent.zb$hiddenEffect()) {
                var layer = (StatusEffectDuration) hidden;
                if (orbSlow(hidden)) parent.zb$setHiddenEffect(layer.zb$hiddenEffect());
                else parent = layer;
            }
        }
    }

    private static boolean orbSlow(StatusEffectInstance effect) {
        return effect.getAmplifier() == SLOW_AMPLIFIER && effect.shouldShowParticles();
    }

    void clear() {
        clearSlow();
        if (body != null) {
            guns.untrack(body);
            effects.remove(body);
            effects.remove(bar.entity());
        }
        shells.forEach(effects::remove);
        shells.clear();
        body = null;
        bar = null;
        age = 0;
    }
}
