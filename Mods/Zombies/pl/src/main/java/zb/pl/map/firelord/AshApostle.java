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
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterials;
import net.minecraft.item.equipment.trim.ArmorTrimPatterns;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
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
import zb.pl.player.SkillDamage;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.FloatingHealth;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** Neutralization elites, the golem lock, and the shelter left by the Apostle. */
final class AshApostle {
    private static final int MAX_HEALTH = 10_000;
    private static final String NAME = "zb.zombie.name.ashesindex";
    private static final String GOLEM = "zb.zombie.name.ashesgolem";
    private static final String GOLEM_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzU4NTYxYmEzNjFiMzdjNmU0NTNjYmQ3MzQ1YmU4ZDk5YWNiOTRkZDA0YjZjMTc4YTc1ZmVkODcwMTYzNWRiIn19fQ==";
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordEliteCues cues;
    private final FirelordShelter shelter;
    private final AshApostleLaser laser;
    private final HeatModel heat;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final Consumer<UUID> kills;
    private final List<Golem> golems = new ArrayList<>();
    private WitherSkeletonEntity body;
    private FloatingHealth bar;
    private TextDisplayEntity icon;
    private CombatArmor armor;
    private int health;
    private boolean unlocked, announced;
    private String lastWeaponAttacker;

    AshApostle(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, SkillDamage.Sink immediateDamage, HeatModel heat,
               GunModule guns, MatchEconomy economy, PowerupModule powerups, Consumer<UUID> kills) {
        this.world = world;
        this.visuals = visuals;
        cues = new FirelordEliteCues(world, visuals);
        this.shelter = shelter;
        laser = new AshApostleLaser(world, visuals, shelter, immediateDamage);
        this.heat = heat;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.kills = kills;
    }

    void land(Vec3d at) {
        if (body == null) {
            createApostle(at);
            return;
        }
        if (!announced) {
            announced = true;
            visuals.chat(Text.translatable("zb.zombie.spawn", Text.translatable(NAME)));
            visuals.chat(Text.translatable("zb.zombie.firelord.5.0", Text.translatable(NAME), Text.translatable(GOLEM)));
        }
        var golem = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        FirelordEquipment.setup(golem, at, 1_000, 8, 0.25, Text.translatable(GOLEM));
        golem.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(128);
        golem.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        golem.equipStack(EquipmentSlot.HEAD, FirelordEquipment.head(GOLEM_SKIN));
        golem.equipStack(EquipmentSlot.CHEST, FirelordEquipment.dye(Items.LEATHER_CHESTPLATE, 3_604_480, null));
        golem.equipStack(EquipmentSlot.LEGS, FirelordEquipment.dye(Items.LEATHER_LEGGINGS, 3_604_480, null));
        golem.equipStack(EquipmentSlot.FEET, FirelordEquipment.dye(Items.LEATHER_BOOTS, 11_340_041, null));
        golem.addCommandTag("zb.pl.ash_golem");
        golem.addCommandTag("zb.pl.round_mob");
        golem.addCommandTag("zb.pl.debug_clear_mob");
        var entry = new Golem(golem);
        golems.add(entry);
        visuals.add(golem);
        guns.track(golem, (player, gun, hit) -> hitGolem(entry, player, gun, gun.isGun() && GunModule.criticalHit(hit)),
                entry.health, null, false, () -> entry.health);
        landing(at);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, at.add(0, 1, 0), 1.5f, 1);
    }

    boolean live() { return body != null && body.isAlive() && !body.isRemoved(); }
    int alive() { return (live() ? 1 : 0) + (int) golems.stream().filter(golem -> golem.body.isAlive()).count(); }

    void tick(List<ServerPlayerEntity> active, int waveBeat, boolean pending) {
        golems.removeIf(golem -> {
            if (golem.body.isAlive() && !golem.body.isRemoved()) return false;
            guns.untrack(golem.body);
            visuals.remove(golem.body);
            return true;
        });
        if (live()) {
            if (icon != null) icon.setPosition(body.getPos().add(0, 4.2, 0));
            bar.tick(health);
            if (!unlocked && !pending && golems.isEmpty()) unlock();
            if (!unlocked) drawLinks();
        }
        laser.tick(live() ? body : null, active, waveBeat);
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        if (target == body && live()) {
            hitApostle(player, null, false);
            return true;
        }
        for (var golem : List.copyOf(golems)) if (golem.body == target) {
            hitGolem(golem, player, null, false);
            return true;
        }
        return false;
    }

    void ghastImpact(Vec3d at, int amount) {
        for (var golem : List.copyOf(golems)) {
            if (golem.body.squaredDistanceTo(at) <= 25 && !shelter.protects(golem.body.getPos())) subtract(golem, amount);
        }
        if (!unlocked || !live() || body.squaredDistanceTo(at) > 25 || shelter.protects(body.getPos())) return;
        health -= amount;
        if (health <= 0) die();
        else bar.damage(health);
    }

    void clear() {
        removeApostle();
        for (var golem : golems) {
            guns.untrack(golem.body);
            visuals.remove(golem.body);
        }
        golems.clear();
        health = 0;
        unlocked = announced = false;
        lastWeaponAttacker = null;
    }

    private void createApostle(Vec3d at) {
        body = Objects.requireNonNull(EntityType.WITHER_SKELETON.create(world, SpawnReason.COMMAND));
        FirelordEquipment.setup(body, at, MAX_HEALTH, 12, 0.20, Text.translatable(NAME));
        body.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1.5);
        body.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(128);
        body.setGlowing(true);
        body.setInvulnerable(true);
        var registries = world.getRegistryManager();
        var trim = new ArmorTrim(registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(ArmorTrimMaterials.REDSTONE),
                registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(ArmorTrimPatterns.COAST));
        body.equipStack(EquipmentSlot.HEAD, FirelordEquipment.dye(Items.LEATHER_HELMET, 10_878_976, trim));
        body.equipStack(EquipmentSlot.CHEST, FirelordEquipment.dye(Items.LEATHER_CHESTPLATE, 10_878_976, trim));
        body.equipStack(EquipmentSlot.MAINHAND, FirelordEquipment.cosmeticWeapon(Items.GOLDEN_SWORD));
        body.addCommandTag("zb.pl.ash_apostle");
        body.addCommandTag("zb.pl.round_mob");
        body.addCommandTag("zb.pl.debug_clear_mob");
        visuals.add(body);
        health = MAX_HEALTH;
        armor = new CombatArmor(40);
        guns.track(body, (player, gun, hit) -> hitApostle(player, gun, gun.isGun() && GunModule.criticalHit(hit)),
                MAX_HEALTH, armor, false, () -> health);
        guns.hitFeedbackRoute(body, GunModule.HitFeedbackRoute.SPECIAL_DAMAGE);
        guns.gunResistance(body, 100);
        bar = FloatingHealth.authoredThresholds(world, body, 30, MAX_HEALTH, 3.4, 5, 5, FirelordVisuals.TAG, visuals::add);
        icon = Objects.requireNonNull(EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND));
        icon.setPosition(at.add(0, 4.2, 0));
        DisplayText text = (DisplayText) icon;
        text.zb$text(Text.translatable("zb.zombie.ashes"));
        text.zb$background(0);
        text.zb$flags((byte) 3);
        DisplayTransform pose = (DisplayTransform) icon;
        pose.zb$billboard(DisplayEntity.BillboardMode.CENTER);
        pose.zb$transform(new AffineTransformation(null, null, new Vector3f(5), null));
        visuals.add(icon);
        landing(at);
        for (var player : world.getPlayers()) if (FirelordArena.inArena(player)) {
            player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 2, 1);
            player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.HOSTILE, 2, 1);
        }
    }

    private void landing(Vec3d at) {
        cues.point(ParticleTypes.FLASH, at.add(0, 1, 0));
        cues.point(ParticleTypes.EXPLOSION, at.add(0, 1, 0));
    }

    private void unlock() {
        unlocked = true;
        body.setInvulnerable(false);
        guns.hitFeedbackRoute(body, GunModule.HitFeedbackRoute.COMMON_DAMAGE);
        cues.unlock(body.getPos());
    }

    private void drawLinks() {
        Vec3d to = body.getPos().add(0, 5, 0);
        for (var golem : golems) cues.link(golem.body.getPos(), to, ParticleTypes.FLAME);
    }

    private void hitApostle(ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        if (!live()) return;
        if (!unlocked) {
            if (gun != null) cues.blocked(body.getPos());
            return;
        }
        if (gun != null) lastWeaponAttacker = player == null ? null : player.getGameProfile().getName();
        reward(player, gun, critical);
        CombatFeedback.hurt(world, body, player, gun);
        health -= gun == null ? armor.reduce(60) : gun.healthDamage(armor, heat.gunPercent(), critical, 100);
        MobHealthView.sync(body, health, MAX_HEALTH);
        if (health > 0) {
            bar.damage(health);
            return;
        }
        if (player != null) kills.accept(player.getUuid());
        die();
    }

    private void hitGolem(Golem golem, ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        reward(player, gun, critical);
        CombatFeedback.hurt(world, golem.body, player, gun);
        int amount = gun == null ? 60 : gun.healthDamage(heat.gunPercent(), critical, 100);
        if (powerups.active(Powerup.INSTAKILL) && (gun == null || gun.allowsInstantKill())) amount = golem.health;
        if (amount >= golem.health && player != null) kills.accept(player.getUuid());
        subtract(golem, amount);
    }

    private void subtract(Golem golem, int amount) {
        golem.health -= amount;
        MobHealthView.sync(golem.body, golem.health, 1_000);
        if (golem.health > 0) return;
        guns.untrack(golem.body);
        golem.body.kill(world);
        golems.remove(golem);
        visuals.remove(golem.body);
    }

    private void reward(ServerPlayerEntity player, CombatStrike gun, boolean critical) {
        if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
        CombatFeedback.reward(economy, player, powerups.gold(gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
    }

    private void die() {
        var at = body.getPos();
        removeApostle();
        cues.death(at);
        Vec3d soundAt = at.add(0, 4, 0);
        visuals.sound(SoundEvents.ITEM_TRIDENT_RETURN, SoundCategory.HOSTILE, soundAt, 3, 0);
        visuals.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.HOSTILE, soundAt, 3, 0);
        shelter.start(at);
        powerups.drop(Powerup.PURIFICATION, at.add(0, 1.5, 0), false);
        powerups.drop(Powerup.PURIFICATION, at.add(1, 1.5, 0), false);
        powerups.drop(Powerup.MAXAMMO, at.add(-1, 1.5, 0), false);
        visuals.chat(Text.translatable("zb.zombie.firelord.6"));
        if (lastWeaponAttacker != null) {
            visuals.chat(Text.translatable("zb.zombie.killed", Text.literal(lastWeaponAttacker), Text.translatable(NAME)));
        }
    }

    void clearCastDisplays() {
        if (icon != null) visuals.remove(icon);
        icon = null;
        laser.removeRune();
    }

    private void removeApostle() {
        if (body == null) return;
        guns.untrack(body);
        visuals.remove(body);
        visuals.remove(bar.entity());
        clearCastDisplays();
        laser.clear();
        body = null;
        bar = null;
    }

    private static final class Golem {
        final MobEntity body;
        int health = 1000;
        Golem(MobEntity body) { this.body = body; }
    }
}
