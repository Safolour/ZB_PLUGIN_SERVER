package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterials;
import net.minecraft.item.equipment.trim.ArmorTrimPatterns;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.economy.MatchEconomy;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.presentation.CombatFeedback;
import zb.pl.map.temperature.HeatModel;
import zb.pl.mixin.DisplayText;
import zb.pl.mixin.DisplayTransform;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.FloatingHealth;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** The Spirit Commander is exposed and protects its golems until the commander's death. */
final class SpiritCommander {
    private static final int HEALTH = 10_000;
    private static final int MINION_HEALTH = 2_400;
    private static final Text NAME = Text.translatable("zb.zombie.name.spiritorder");
    private static final Text GOLEM_NAME = Text.translatable("zb.zombie.name.spiritgolem");
    private static final String GOLEM_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOWRjN2NhOGRhYzhjNTZjMjE2OTFkNDJjZjQxYjM4N2I2ODE3MWVlNmNiNGFlYjViZTc2NzU0OWJjOGRlYjMifX19";
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordEliteCues cues;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final HeatModel heat;
    private final Consumer<UUID> kills;
    private final Runnable clearApostleCastDisplays;
    private final List<Minion> minions = new ArrayList<>();
    private StrayEntity body;
    private TextDisplayEntity icon;
    private FloatingHealth bar;
    private CombatArmor armor;
    private int health;

    SpiritCommander(ServerWorld world, FirelordVisuals visuals, GunModule guns,
                    MatchEconomy economy, PowerupModule powerups, HeatModel heat, Consumer<UUID> kills,
                    Runnable clearApostleCastDisplays) {
        this.world = world;
        this.visuals = visuals;
        cues = new FirelordEliteCues(world, visuals);
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.heat = heat;
        this.kills = kills;
        this.clearApostleCastDisplays = clearApostleCastDisplays;
    }

    void spawnCommander(Vec3d at) {
        body = Objects.requireNonNull(EntityType.STRAY.create(world, SpawnReason.COMMAND));
        FirelordEquipment.setup(body, at, HEALTH, 27, 0.20, NAME);
        body.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1.8);
        body.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(128);
        body.setGlowing(true);
        var registries = world.getRegistryManager();
        var trim = new ArmorTrim(registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(ArmorTrimMaterials.DIAMOND),
                registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(ArmorTrimPatterns.COAST));
        body.equipStack(EquipmentSlot.HEAD, FirelordEquipment.dye(Items.LEATHER_HELMET, 39_846, trim));
        body.equipStack(EquipmentSlot.CHEST, FirelordEquipment.dye(Items.LEATHER_CHESTPLATE, 37_030, trim));
        body.equipStack(EquipmentSlot.MAINHAND, FirelordEquipment.cosmeticWeapon(Items.DIAMOND_SWORD));
        body.addCommandTag("zb.pl.spirit_commander");
        body.addCommandTag("zb.pl.round_mob");
        body.addCommandTag("zb.pl.debug_clear_mob");
        visuals.add(body);
        health = HEALTH;
        armor = new CombatArmor(40);
        guns.track(body, (player, gun, hit) -> hitCommander(player, gun, gun.isGun() && GunModule.criticalHit(hit)),
                health, armor, false, () -> health);
        guns.gunResistance(body, 100);
        for (var minion : minions) setShielded(minion, true);
        bar = FloatingHealth.authoredThresholds(world, body, 30, health, 3.4, 5, 5, FirelordVisuals.TAG, visuals::add);
        icon = Objects.requireNonNull(EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND));
        icon.setPosition(at.add(0, 4.2, 0));
        DisplayText text = (DisplayText) icon;
        text.zb$text(Text.translatable("zb.zombie.spirit"));
        text.zb$background(0);
        text.zb$flags((byte) 3);
        DisplayTransform pose = (DisplayTransform) icon;
        pose.zb$billboard(DisplayEntity.BillboardMode.CENTER);
        pose.zb$transform(new AffineTransformation(null, null, new Vector3f(5), null));
        visuals.add(icon);
        visuals.chat(Text.translatable("zb.zombie.spawn", NAME));
        visuals.chat(Text.translatable("zb.zombie.firelord.5.1", NAME, GOLEM_NAME));
    }

    void spawnMinion(Vec3d at) {
        var zombie = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        FirelordEquipment.setup(zombie, at, MINION_HEALTH, 8, 0.25, GOLEM_NAME);
        zombie.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(128);
        zombie.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        zombie.equipStack(EquipmentSlot.HEAD, FirelordEquipment.head(GOLEM_SKIN));
        zombie.equipStack(EquipmentSlot.CHEST, FirelordEquipment.dye(Items.LEATHER_CHESTPLATE, 12_050_667, null));
        zombie.equipStack(EquipmentSlot.LEGS, FirelordEquipment.dye(Items.LEATHER_LEGGINGS, 12_050_667, null));
        zombie.equipStack(EquipmentSlot.FEET, FirelordEquipment.dye(Items.LEATHER_BOOTS, 1_212_571, null));
        zombie.addCommandTag("zb.pl.spirit_golem");
        zombie.addCommandTag("zb.pl.round_mob");
        zombie.addCommandTag("zb.pl.debug_clear_mob");
        var minion = new Minion(zombie);
        minions.add(minion);
        visuals.add(zombie);
        guns.track(zombie, (player, gun, hit) -> hitMinion(minion, player, gun, gun.isGun() && GunModule.criticalHit(hit)),
                minion.health, null, false, () -> minion.health);
        setShielded(minion, commanding());
    }

    private void setShielded(Minion minion, boolean shielded) {
        minion.body.setInvulnerable(shielded);
        guns.gunResistance(minion.body, shielded ? 100 : 0);
        guns.hitFeedbackRoute(minion.body, shielded ? GunModule.HitFeedbackRoute.SPECIAL_DAMAGE
                : GunModule.HitFeedbackRoute.COMMON_DAMAGE);
    }

    void tick() {
        minions.removeIf(minion -> {
            if (minion.body.isAlive()) return false;
            removeMinion(minion);
            return true;
        });
        if (body != null && !body.isAlive()) {
            die();
            return;
        }
        if (!commanding()) return;
        bar.tick(health);
        Vec3d to = body.getPos().add(0, 4.2, 0);
        icon.setPosition(to);
        for (var minion : minions) cues.link(minion.body.getPos(), to, ParticleTypes.SOUL_FIRE_FLAME);
    }

    int alive() { return (commanding() ? 1 : 0) + minions.size(); }

    boolean slash(ServerPlayerEntity player, Entity target) {
        if (target == body) {
            hitCommander(player, null, false);
            return true;
        }
        for (var minion : List.copyOf(minions)) if (target == minion.body) {
            hitMinion(minion, player, null, false);
            return true;
        }
        return false;
    }

    void clear() {
        removeCommander();
        minions.forEach(this::removeMinion);
        minions.clear();
    }

    private boolean commanding() { return body != null && body.isAlive(); }

    private void hitCommander(ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        if (!commanding()) return;
        reward(player, gun, critical);
        CombatFeedback.hurt(world, body, player, gun);
        health -= gun == null ? armor.reduce(60) : gun.healthDamage(armor, heat.gunPercent(), critical, 100);
        MobHealthView.sync(body, health, HEALTH);
        if (health > 0) {
            bar.damage(health);
            return;
        }
        if (player != null) kills.accept(player.getUuid());
        die();
    }

    private void hitMinion(Minion minion, ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        if (!minion.body.isAlive()) return;
        if (commanding()) {
            if (gun != null) cues.blocked(minion.body.getPos());
            return;
        }
        reward(player, gun, critical);
        CombatFeedback.hurt(world, minion.body, player, gun);
        int amount = gun == null ? 60 : gun.healthDamage(heat.gunPercent(), critical, 100);
        if (powerups.active(Powerup.INSTAKILL) && (gun == null || gun.allowsInstantKill())) amount = minion.health;
        minion.health -= amount;
        MobHealthView.sync(minion.body, minion.health, MINION_HEALTH);
        if (minion.health > 0) return;
        if (player != null) kills.accept(player.getUuid());
        minion.body.kill(world);
        removeMinion(minion);
        minions.remove(minion);
    }

    private void reward(ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
        CombatFeedback.reward(economy, player, powerups.gold(gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
    }

    private void die() {
        var at = body.getPos();
        removeCommander();
        for (var minion : minions) setShielded(minion, false);
        cues.unlock(at);
        clearApostleCastDisplays.run();
        cues.death(at);
        powerups.drop(Powerup.PURIFICATION, at.add(0, 1.5, 0), false);
        powerups.drop(Powerup.PURIFICATION, at.add(1, 1.5, 0), false);
        powerups.drop(Powerup.MAXAMMO, at.add(-1, 1.5, 0), false);
    }

    private void removeCommander() {
        if (body == null) return;
        guns.untrack(body);
        visuals.remove(body);
        visuals.remove(icon);
        visuals.remove(bar.entity());
        body = null;
        icon = null;
        bar = null;
    }

    private void removeMinion(Minion minion) {
        guns.untrack(minion.body);
        visuals.remove(minion.body);
    }

    private static final class Minion {
        final MobEntity body;
        int health = MINION_HEALTH;
        Minion(MobEntity body) { this.body = body; }
    }
}
