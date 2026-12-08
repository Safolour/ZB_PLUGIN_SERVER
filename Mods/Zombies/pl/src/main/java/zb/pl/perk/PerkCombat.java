package zb.pl.perk;

import zb.pl.perk.GoldThrower;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.mixin.EntityVisualFire;
import zb.pl.powerup.Powerup;
import zb.pl.presentation.CombatFeedback;
import zb.pl.player.PlayerAbsorption;
import zb.pl.powerup.PowerupModule;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.LightningStrike;
import zb.pl.weapon.WeaponPerks;

/** Shared hit and shot hooks for the vending perks, including persistent enemy effects. */
public final class PerkCombat implements WeaponPerks {
    private static final CombatStrike.Bonus SELF_EXPLOSION = new CombatStrike.Bonus(500);
    private static final CombatStrike.Bonus FLAME_BURN = new CombatStrike.Bonus(10, false);
    private static final CombatStrike.Bonus FIRE_ENEMY_BURN = new CombatStrike.Bonus(5, false);
    private final GunModule guns;
    private final GravityVortices vortices;
    private final LightningStrike lightning;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final IntSupplier participants;
    private final Predicate<LivingEntity> fireEnemy, scheduledDrop;
    private final GoldThrower goldThrower;
    private final Map<LivingEntity, Burn> burns = new HashMap<>();
    private final Map<ServerPlayerEntity, Gun> ashBulletShooters = new HashMap<>();
    private final Map<LivingEntity, Integer> neutralizationHealth = new HashMap<>();
    private final List<Thunder> thunder = new ArrayList<>();

    public PerkCombat(GunModule guns, GravityVortices vortices, LightningStrike lightning, MatchEconomy economy, PowerupModule powerups,
                      IntSupplier participants, Predicate<ServerPlayerEntity> participating, Predicate<LivingEntity> fireEnemy,
                      Predicate<LivingEntity> scheduledDrop) {
        this.guns = guns;
        this.vortices = vortices;
        this.lightning = lightning;
        this.economy = economy;
        this.powerups = powerups;
        this.participants = participants;
        this.fireEnemy = fireEnemy;
        this.scheduledDrop = scheduledDrop;
        goldThrower = new GoldThrower(economy, powerups::gold, participants, participating, player -> PlayerPerks.has(player, "gold_thrower"));
    }

    @Override public boolean has(ServerPlayerEntity player, Kind kind) {
        return PlayerPerks.has(player, switch (kind) {
            case DOUBLE_AMMO -> "double_bullet";
            case QUICK_FIRE -> "quick_fire";
            case GOLD_THROWER -> "gold_thrower";
            case LIGHTNING_BULLET -> "lightning_bullet";
            case FAST_REGENERATION -> "fast_regeneration";
            case GRAVITY_BULLET -> "gravity_bullet";
        });
    }

    @Override public GoldThrower goldThrower() { return goldThrower; }

    public boolean hasScheduledDrop(LivingEntity target) { return scheduledDrop.test(target); }

    public void leftClick(ServerPlayerEntity player) { goldThrower.leftClick(player); }

    public void shooting(ServerPlayerEntity player, Gun gun) {
        boolean flamethrower = gun.family() == Gun.ASHES_FLAMETHROWER;
        if (flamethrower && player.getHealth() >= 2) {
            // The weapon's own exchange keeps one point of red health and has no perk setting.
            player.setHealth(player.getHealth() - 1);
            guns.addAshAbsorption(player, gun, 2);
        }
        if (!PlayerPerks.has(player, "ashes_bullet")) return;
        if (flamethrower) ashBulletShooters.put(player, gun);
        else ashBulletShooters.putIfAbsent(player, gun);
    }

    /** Resolve the passive once after the tick's weapon effects, with the ash flamethrower taking priority. */
    public void finishShooting() {
        ashBulletShooters.forEach((player, gun) -> {
            var ashes = PlayerPerks.item(player, "ashes_bullet");
            if (player.isAlive() && !ashes.isEmpty() && spendAshBulletHealth(player, ashes.getCount())
                    && gun.family() == Gun.ASHES_FLAMETHROWER) guns.addAshAbsorption(player, gun, 2);
        });
        ashBulletShooters.clear();
    }

    private static boolean spendAshBulletHealth(ServerPlayerEntity player, int setting) {
        if (setting == 1 && player.isSneaking()) return false;
        int minimumTenths = setting <= 1 ? 10 : Math.max(10, (int) player.getMaxHealth() * setting / 10);
        if (healthTenths(player) - 20 < minimumTenths) return false;
        player.setHealth(player.getHealth() - 2);
        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.5f, 1);
        return true;
    }

    private static int healthTenths(ServerPlayerEntity player) {
        return (int) Math.floor(player.getHealth() * 10.0);
    }

    public CombatStrike modify(ServerPlayerEntity player, CombatStrike input, LivingEntity target, GoldThrower.Shot shot) {
        if (!input.isGun() && input.hitGold() == 0) return input;
        int ashes = 0;
        if (input.isGun() && PlayerPerks.has(player, "ashes_bullet")) {
            int missingTenths = Math.max(0, (int) player.getMaxHealth() * 10 - healthTenths(player));
            ashes = missingTenths * 5 / 10;
        }
        boolean hasPerk = PlayerPerks.has(player, "gold_thrower");
        int percent = hasPerk || shot != null ? GoldThrower.percent(participants.getAsInt()) : 0;
        int reduction = hasPerk ? percent : 0;
        int rewardCut = shot == null ? 0 : percent;
        int amplification = PlayerPerks.has(player, "absorptionconversion") && !PlayerPerks.resistantMode(player)
                ? absorptionPercent(player, guns, 150) : 0;
        int damagePercent = input.damagePercent() - reduction + amplification;
        boolean neutralize = input.isGun() && neutralizing(input.sourceGun())
                && PlayerPerks.has(player, "neutralization_bullet") && guns.acceptsNeutralization(target);
        if (ashes == 0 && damagePercent == input.damagePercent() && rewardCut == 0 && !neutralize) return input;
        IntSupplier extra = neutralize ? () -> neutralizationHealth.computeIfAbsent(target, guns::remainingHealth) / 50 : null;
        return new Adjusted(input.preArmorBonus() + ashes, damagePercent, rewardCut, extra, input);
    }

    private static boolean neutralizing(Gun gun) {
        if (gun == null) return false;
        return switch (gun.family()) {
            case FLAMETHROWER, SOUL_FLAMETHROWER, ASHES_FLAMETHROWER, SUMMER -> true;
            default -> false;
        };
    }

    public int knockback(ServerPlayerEntity player, int amount) { return knockback(player, amount, true); }

    public int knockback(ServerPlayerEntity player, int amount, boolean canReverse) {
        if (PlayerPerks.has(player, "no_knockback")) amount = Math.floorDiv(amount * 150, 100);
        return canReverse && PlayerPerks.has(player, "gravity_bullet") ? -amount : amount;
    }

    public boolean magnetic(ServerPlayerEntity player) { return PlayerPerks.has(player, "magnetic_bullet"); }

    public void afterHit(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, GoldThrower.Shot shot, boolean reservedDrop) {
        if (!strike.usesRangedContactEffects() || enemy.getCommandTags().contains("zb.pl.escape_ray_target")
                || enemy.getCommandTags().contains("skill.firelord.shield")
                || enemy.getCommandTags().contains("zb.pl.neutralization_ghast")) return;
        if (enemy.isRemoved() || !enemy.isAlive()) {
            if (strike.isGun() && !reservedDrop && PlayerPerks.has(player, "gold_thrower")) goldDrop(player, enemy, shot);
            return;
        }
        if (PlayerPerks.has(player, "frozen_bullet")) guns.freezeBulletTarget(enemy);
        if (!strike.isGun()) return;
        if (PlayerPerks.has(player, "flame_bullet")) {
            visualFire(enemy, true);
            burns.put(enemy, new Burn(player.getUuid(), 60));
        }
        var random = player.getRandom();
        if (PlayerPerks.has(player, "gravity_bullet") && random.nextInt(100) < 5) {
            vortices.forBullet(player.getWorld(), enemy.getPos());
        }
        if (PlayerPerks.has(player, "lightning_bullet") && random.nextInt(100) < 10) {
            thunder.add(new Thunder(player, enemy, enemy.getPos(), player.getWorld().getTime() + 1));
        }
    }

    private void goldDrop(ServerPlayerEntity player, LivingEntity enemy, GoldThrower.Shot shot) {
        var counts = guns.counts(player.getUuid());
        if (player.getRandom().nextInt(10_000) >= GoldThrower.dropChance(counts.hits(), counts.shots())) return;
        boolean golden = shot == null ? GoldThrower.golden(Gun.of(player.getMainHandStack())) : shot.golden();
        powerups.dropFromMonster(golden ? Powerup.QUADRUPLEGOLD : Powerup.TRIPLEGOLD, enemy.getPos(), true);
    }

    public void downed(ServerPlayerEntity player) {
        if (!PlayerPerks.has(player, "selfexplosion")) return;
        var world = player.getWorld();
        var at = player.getPos();
        PlParticles.other(world, ParticleTypes.EXPLOSION_EMITTER, false, false, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.RECORDS, 4, 0.8f);
        int affected = 0;
        for (var target : guns.targets(world, at, 5)) {
            if (!guns.bonusHit(player, target, SELF_EXPLOSION)) continue;
            if (!target.getCommandTags().contains("zb.pl.escape_ray_target")) affected++;
            guns.knockback(target, at, 300);
        }
        CombatFeedback.reward(economy, player, powerups.gold(10 * affected), "zb.item.perk.selfexplosion.gold");
    }

    public void tick(int round) {
        goldThrower.tick();
        neutralizationHealth.keySet().removeIf(target -> !target.isAlive());
        for (var entry : List.copyOf(burns.entrySet())) {
            var target = entry.getKey();
            var burn = entry.getValue();
            int ticks = burn.remaining - 1;
            if (!target.isAlive()) {
                burns.remove(target);
                visualFire(target, false);
                continue;
            }
            if (ticks == 0) {
                burns.remove(target);
                visualFire(target, false);
            } else burns.put(target, new Burn(burn.owner, ticks));
            if (ticks % 20 == 0) {
                var at = target.getPos().add(0, 1, 0);
                var world = (ServerWorld) target.getWorld();
                var owner = world.getServer().getPlayerManager().getPlayer(burn.owner);
                if (owner != null && owner.isRemoved()) owner = null;
                guns.bonusHit(owner, target, fireEnemy.test(target) ? FIRE_ENEMY_BURN : FLAME_BURN);
                burnParticles(world, at, round);
            }
        }
        thunder.removeIf(this::tickThunder);
    }

    public void clear() {
        goldThrower.clear();
        ashBulletShooters.clear();
        burns.keySet().forEach(target -> visualFire(target, false));
        burns.clear();
        neutralizationHealth.clear();
        thunder.clear();
    }

    private static void burnParticles(ServerWorld world, Vec3d at, int round) {
        if (round == 40) {
            PlParticles.otherNormalLevels(world, ParticleTypes.FLAME, at, 5, 2, 0.25, 0.5, 0.25, 0.02);
            if (ThreadLocalRandom.current().nextBoolean()) {
                PlParticles.otherNormalLevels(world, ParticleTypes.FLAME, at, -1, 1, 0.25, 0.5, 0.25, 0.02);
            }
        } else {
            world.spawnParticles(ParticleTypes.FLAME, false, false, at.x, at.y, at.z, 5, 0.25, 0.5, 0.25, 0.02);
        }
    }

    private static void visualFire(LivingEntity target, boolean active) {
        ((EntityVisualFire) target).zb$visualFire(active);
        target.setOnFire(target.getFireTicks() > 0);
    }

    public static int defense(ServerPlayerEntity player, GunModule guns) {
        if (!PlayerPerks.has(player, "absorptionconversion") || !PlayerPerks.resistantMode(player)) return 0;
        return absorptionPercent(player, guns, 75);
    }

    private static int absorptionPercent(ServerPlayerEntity player, GunModule guns, int maximum) {
        float reserve = guns == null ? 0 : guns.storedAshAbsorption(player);
        return (int) (Math.min(120, PlayerAbsorption.amount(player) + reserve) * maximum / 120);
    }

    private record Adjusted(int preArmorBonus, int damagePercent, int rewardCut, IntSupplier neutralization,
                            CombatStrike base) implements CombatStrike {
        public int damageTenths() { return base.damageTenths(); }
        public int extraDamage() { return base.extraDamage() + (neutralization == null ? 0 : neutralization.getAsInt()); }
        public int hitGold() { return base.hitGold(); }
        public int criticalGold() { return base.criticalGold(); }
        public int rewardAfterMultipliers(int reward) { return GoldThrower.cutReward(base.rewardAfterMultipliers(reward), rewardCut); }
        public boolean isGun() { return base.isGun(); }
        public Gun sourceGun() { return base.sourceGun(); }
        public boolean usesRangedContactEffects() { return base.usesRangedContactEffects(); }
        public boolean showsHurtFeedback() { return base.showsHurtFeedback(); }
        public int knockbackPower() { return base.knockbackPower(); }
        public String rewardCaption() { return base.rewardCaption(); }
        public boolean paysOnHit() { return base.paysOnHit(); }
        public boolean usesHeat() { return base.usesHeat(); }
        public boolean allowsInstantKill() { return base.allowsInstantKill(); }
    }
    private record Burn(UUID owner, int remaining) { }

    private boolean tickThunder(Thunder strike) {
        var player = strike.player();
        var target = strike.target();
        if (!guns.hittable(target) || target.getWorld() != player.getWorld() || player.isRemoved()) return true;
        if (player.getWorld().getTime() < strike.due()) return false;
        lightning.fromPerk(player, strike.center());
        return true;
    }

    private record Thunder(ServerPlayerEntity player, LivingEntity target, Vec3d center, long due) { }
}
