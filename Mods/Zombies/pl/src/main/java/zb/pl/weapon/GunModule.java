package zb.pl.weapon;

import zb.pl.presentation.ActorVisibility;
import zb.pl.weapon.BlueprintRoll;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.CopperShotEffects;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunHitbox;
import zb.pl.weapon.GunKnockback;
import zb.pl.weapon.GunMagazine;
import zb.pl.weapon.GunPresentation;
import zb.pl.weapon.GunRayAim;
import zb.pl.weapon.RangedSkill;
import zb.pl.weapon.WeaponSlows;

import zb.pl.presentation.ParticleAudience;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.weapon.WeaponBlocks;
import zb.pl.perk.GoldThrower;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobEntityHooks;
import zb.pl.presentation.CombatFeedback;
import zb.pl.presentation.MatchActionBar;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_CHARGE;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_STATUS;
import zb.pl.player.PlayerAbsorption;

/** Per-player firearms, input, hit dispatch and the original ammo readouts. */
public final class GunModule {
    @FunctionalInterface
    public interface Target {
        /** Only delayed bonus damage can arrive without a connected shooter. */
        void hit(ServerPlayerEntity shooter, CombatStrike strike, EntityHitResult hit);
    }

    public record HeldAmmo(Gun gun, int count, int capacity) {}

    public static final class StoredGun {
        private final Gun gun;
        private final ItemStack item;
        private final int ammo, loaded, fired;
        private final float ashReserve;
        private final BlueprintRoll blueprint;
        private boolean refillOnRestore;

        private StoredGun(Gun gun, ItemStack item, int ammo, int loaded, int fired, float ashReserve, BlueprintRoll blueprint) {
            this.gun = gun;
            this.item = item.copy();
            this.ammo = ammo;
            this.loaded = loaded;
            this.fired = fired;
            this.ashReserve = ashReserve;
            this.blueprint = blueprint;
        }

        public Gun gun() { return gun; }
        public Text name() { return item.getName(); }
        public ItemStack display() { return item.copyWithCount(1); }

        public void refill() {
            refillOnRestore = true;
            item.setDamage(0);
        }
    }
    public record ShotCounts(int shots, int hits, int headshots) {}

    /** The legacy selectors opt into extra reach and the giant head test independently. */
    public enum TargetShape {
        STANDARD(false, false),
        EXTENDED(true, false),
        GIANT(true, true);

        private final boolean extendsAboveBody;
        private final boolean giantHead;

        TargetShape(boolean extendsAboveBody, boolean giantHead) {
            this.extendsAboveBody = extendsAboveBody;
            this.giantHead = giantHead;
        }
    }

    private static final Identifier MACHINEGUN_SPEED = Identifier.of("zb_pl", "machinegun_speed");
    private static final double[][] SHOTGUN_OFFSETS = {
            {0.0625, 0.0625}, {0, 0.0625}, {-0.0625, 0.0625}, {0.0625, 0}, {-0.0625, 0},
            {0, 0.03175}, {0, -0.03175}, {0.0625, -0.0625}, {0, -0.0625}, {-0.0625, -0.0625}
    };
    private static final double[][] RAINBOW_SHOTGUN_OFFSETS = {
            {0, 0}, {0.1, 0.1}, {0.1, -0.1}, {-0.1, 0.1}, {-0.1, -0.1}
    };
    private final GunKnockback gunKnockback = new GunKnockback();
    private final AirGunWaves airWaves;
    private final SeasonalCombat seasonal;
    private final MovingGunShots moving;
    private final WeaponSlows slows = new WeaponSlows();
    private final BeamGunSkills beams;
    private final FunctionLaser laser;
    private final ParadoxDreams paradoxDreams;
    private final ParadoxProjectiles paradoxShots;

    public record TargetRules(Predicate<LivingEntity> contactOnly, Predicate<LivingEntity> noWeaponCharge) {
        public static final TargetRules DEFAULT = new TargetRules(target -> false, target -> false);
    }

    /** Mirrors whether the old weapon damage dispatcher reached its shared player-hit feedback call. */
    public enum HitFeedbackRoute {
        COMMON_DAMAGE,
        SPECIAL_DAMAGE;

        public boolean playsConfirmation(boolean gunStrike) {
            return gunStrike && this == COMMON_DAMAGE;
        }
    }

    private final MatchActionBar actionBar;
    private final ParticleAudience particles;
    private final TargetRules targetRules;
    private final IntSupplier onlineParticipants;
    private final Predicate<ServerPlayerEntity> combatant;

    public GunModule(MatchActionBar actionBar, Predicate<ServerPlayerEntity> active, Predicate<LivingEntity> fireEnemy,
                     IntSupplier onlineParticipants, ParticleAudience particles, TargetRules targetRules) {
        GunTrails.validateCatalog();
        this.actionBar = actionBar;
        this.particles = particles;
        this.targetRules = targetRules;
        airWaves = new AirGunWaves(gunKnockback, particles);
        this.onlineParticipants = onlineParticipants;
        combatant = active;
        seasonal = new SeasonalCombat(this, active, fireEnemy);
        moving = new MovingGunShots(this, fireEnemy);
        beams = new BeamGunSkills(this, actionBar, active);
        laser = new FunctionLaser(this, actionBar, active);
        paradoxDreams = new ParadoxDreams(this, actionBar, active);
        paradoxShots = new ParadoxProjectiles(this, paradoxDreams);
    }

    private java.util.function.IntSupplier matchDamage = () -> 100;

    public void matchDamage(java.util.function.IntSupplier multiplier) { matchDamage = multiplier; }

    private CombatStrike scaled(CombatStrike strike) {
        int percent = matchDamage.getAsInt();
        return percent == 100 ? strike : new CombatStrike.Scaled(strike, percent);
    }

    public void perkCombat(WeaponPerks value) { perks = value; }

    public Vec3d waveOrigin(ServerPlayerEntity player) { return paradoxDreams.spawnOrigin(player); }
    public boolean dreamBlocksRound() { return paradoxDreams.delayingRound(); }
    public boolean captive(LivingEntity entity) { return entity.getCommandTags().contains(ParadoxDreams.CAPTIVE); }

    boolean mayHit(ServerPlayerEntity shooter, LivingEntity enemy) { return paradoxDreams.mayHit(shooter, enemy); }
    public void releaseDream(UUID owner) { paradoxDreams.remove(owner); }

    public void resetParadox() {
        paradoxDreams.clear();
        paradoxShots.clear();
    }

    public void onLoad(Entity entity) {
        seasonal.onLoad(entity);
        moving.onLoad(entity);
        beams.onLoad(entity);
        laser.onLoad(entity);
        paradoxDreams.onLoad(entity);
    }

    private final Map<Object, Barrier> barriers = new HashMap<>();
    private final Map<UUID, Armory> players = new HashMap<>();
    private final Map<LivingEntity, Target> targets = new HashMap<>();
    private record TargetDetails(int birthHealth, CombatArmor armor, boolean floating, IntSupplier health,
                                 TargetShape shape, boolean neutralizationImmune, HitFeedbackRoute hitFeedbackRoute) {
        TargetDetails withHitFeedbackRoute(HitFeedbackRoute route) {
            return new TargetDetails(birthHealth, armor, floating, health, shape, neutralizationImmune, route);
        }
    }
    private final Map<LivingEntity, TargetDetails> targetDetails = new HashMap<>();
    private WeaponPerks perks;
    private Accuracy currentShot;

    public void starter(ServerPlayerEntity player, Gun gun) {
        players.put(player.getUuid(), new Armory());
        equip(player, 1, gun);
    }

    public void equipFunction(ServerPlayerEntity player, int slot, int threshold) {
        equip(player, slot, Gun.FUNCTION);
        FunctionLaser.setThreshold(player.getInventory().getStack(slot), threshold);
    }

    public void equip(ServerPlayerEntity player, int slot, Gun gun) {
        if (slot < 0 || slot > 8) throw new IllegalArgumentException("Invalid gun slot: " + slot);
        var armory = players.get(player.getUuid());
        if (armory == null) throw new IllegalStateException("No equipped weapons for " + player.getUuid());
        BlueprintRoll blueprint = gun == Gun.BLUEPRINT ? BlueprintRoll.roll(player.getRandom(), 0, blueprintLimit()) : null;
        putGun(player, armory, slot, gun, blueprint);
    }

    /** Equip the unlocked offer and return its purchase lines, using the new roll for a Blueprint. */
    public List<Text> equipOffer(ServerPlayerEntity player, int slot, Gun offer) {
        equip(player, slot, unlocked(player, offer));
        var blueprint = players.get(player.getUuid()).slots.get(slot).blueprint;
        return blueprint == null ? offer.shopStatLines() : blueprint.shopStatLines();
    }

    private void putGun(ServerPlayerEntity player, Armory armory, int slot, Gun gun, BlueprintRoll blueprint) {
        var active = new ActiveGun(slot, gun, blueprint);
        configure(player, active);
        active.magazine.refill();
        var replaced = armory.slots.put(slot, active);
        if (armory.shoot == replaced) armory.shoot = null;
        if (armory.reload == replaced) armory.reload = null;
        player.getInventory().setStack(slot, blueprint == null ? gun.createItem() : blueprint.item());
        syncStack(player, active);
    }

    public boolean owns(ServerPlayerEntity player, Gun gun) {
        var armory = players.get(player.getUuid());
        return armory != null && armory.slots.values().stream().anyMatch(slot -> slot.gun.family() == gun.family());
    }

    public Gun unlocked(ServerPlayerEntity player, Gun base) {
        var armory = players.get(player.getUuid());
        return armory == null ? base : armory.upgrades.getOrDefault(base.family(), base);
    }

    public void upgradeHeld(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = held(player, armory);
        if (active == null) return;
        var upgrade = active.gun.upgrade();
        if (upgrade == null) return;
        if (active.gun == Gun.BLUEPRINT && active.blueprint != null) {
            int count = active.blueprint.upgrades() + 1;
            int limit = blueprintLimit();
            var next = count >= limit ? Gun.FUNCTION : Gun.BLUEPRINT;
            BlueprintRoll result = next == Gun.BLUEPRINT ? BlueprintRoll.roll(player.getRandom(), count, limit) : null;
            putGun(player, armory, active.slot, next, result);
            if (result != null) player.sendMessage(Text.translatable("zb.shop.tellraw.17", Text.translatable("zb.shop.tellraw.blueprint")), false);
            return;
        }
        armory.upgrades.put(active.gun.family(), upgrade);
        equip(player, active.slot, upgrade);
        var equipped = armory.slots.get(active.slot);
        equipped.ashReserve = active.ashReserve;
        syncHud(player, armory, equipped);
    }

    private int blueprintLimit() { return 100 * Math.max(1, onlineParticipants.getAsInt()); }

    public StoredGun takeHeld(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = held(player, armory);
        if (active == null) return null;
        armory.slots.remove(active.slot);
        if (armory.shoot == active) armory.shoot = null;
        if (armory.reload == active) armory.reload = null;
        syncHud(player, armory, null);
        return new StoredGun(active.gun, player.getMainHandStack(), active.magazine.ammo(), active.magazine.loaded(), active.fired,
                active.ashReserve, active.blueprint);
    }

    public void restoreStored(ServerPlayerEntity player, int slot, StoredGun stored) {
        var armory = players.get(player.getUuid());
        putGun(player, armory, slot, stored.gun, stored.blueprint);
        var active = armory.slots.get(slot);
        if (stored.refillOnRestore) active.magazine.refill();
        else active.magazine.restore(stored.ammo, stored.loaded);
        active.fired = stored.fired;
        active.ashReserve = stored.ashReserve;
        player.getInventory().setStack(slot, stored.item.copy());
        syncStack(player, active);
        syncHud(player, armory, active);
    }

    public record KitGun(int slot, String id, int ammo, int loaded, int fired, float ashReserve, BlueprintRoll blueprint) {}

    public List<KitGun> kitGuns(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        if (armory == null) return List.of();
        return armory.slots.values().stream()
                .map(active -> new KitGun(active.slot, active.gun.id(), active.magazine.ammo(), active.magazine.loaded(),
                        active.fired, active.ashReserve, active.blueprint))
                .toList();
    }

    public void restoreKitGuns(ServerPlayerEntity player, List<KitGun> saved) {
        var armory = new Armory();
        for (KitGun state : saved) {
            Gun gun = Gun.named(state.id());
            if (gun == null || state.slot() < 0 || state.slot() > 8
                    || Gun.of(player.getInventory().getStack(state.slot())) != gun
                    || (gun == Gun.BLUEPRINT) != (state.blueprint() != null)) continue;
            var active = new ActiveGun(state.slot(), gun, state.blueprint());
            configure(player, active);
            active.magazine.restore(state.ammo(), state.loaded());
            active.fired = Math.max(0, state.fired());
            active.ashReserve = Math.max(0, state.ashReserve());
            armory.slots.put(state.slot(), active);
        }
        players.put(player.getUuid(), armory);
        for (var active : armory.slots.values()) syncStack(player, active);
        syncHud(player, armory, held(player, armory));
    }

    public void clearPlayers() {
        players.clear();
        gunKnockback.clearPending();
        airWaves.clear();
        seasonal.clear();
        moving.clear();
        beams.clear();
        slows.clear();
        laser.clear();
        resetParadox();
    }
    public void removePlayer(UUID player) {
        releaseDream(player);
        players.remove(player);
    }

    public ShotCounts counts(UUID player) {
        var armory = players.get(player);
        return armory == null ? new ShotCounts(0, 0, 0) : new ShotCounts(armory.shots, armory.hits, armory.headshots);
    }

    public void recordCombatHit(ServerPlayerEntity shooter, boolean critical) {
        var armory = players.get(shooter.getUuid());
        if (armory == null) return;
        if (currentShot == null || !currentShot.shooter.equals(shooter.getUuid())) {
            armory.hits++;
            if (critical) armory.headshots++;
        } else {
            if (!currentShot.hit) {
                currentShot.hit = true;
                armory.hits++;
            }
            if (critical && !currentShot.head) {
                currentShot.head = true;
                armory.headshots++;
            }
        }
    }

    boolean oneShot(ServerPlayerEntity shooter, BooleanSupplier attack) { return oneShot(shooter, true, null, attack); }

    boolean oneShot(ServerPlayerEntity shooter, boolean count, GoldThrower.Shot fee, BooleanSupplier attack) {
        Accuracy previous = currentShot;
        currentShot = new Accuracy(shooter.getUuid(), fee);
        if (!count) currentShot.hit = currentShot.head = true;
        try { return attack.getAsBoolean(); }
        finally { currentShot = previous; }
    }

    public void clearInput(UUID player) {
        var armory = players.get(player);
        if (armory == null) return;
        armory.shoot = null;
        armory.reload = null;
        armory.slots.values().forEach(active -> active.burst = 0);
        if (armory.echo != null && armory.echo.copied != null) armory.echo.copied.burst = 0;
        armory.hud = null;
    }

    public static boolean penetrable(BlockState state) { return WeaponBlocks.penetrable(state); }

    public void track(LivingEntity entity, Target target) { track(entity, target, (int) (entity.getMaxHealth() * 10)); }

    public void track(LivingEntity entity, Target target, int initialHealth) {
        if (entity instanceof MobEntity) ActorVisibility.hideMobName(entity);
        targets.put(entity, target);
        targetDetails.putIfAbsent(entity, new TargetDetails(initialHealth, null, false, null, TargetShape.STANDARD,
                false, HitFeedbackRoute.COMMON_DAMAGE));
    }

    public void track(LivingEntity entity, Target target, int initialHealth, CombatArmor armor) {
        track(entity, target, initialHealth, armor, false);
    }

    public void track(LivingEntity entity, Target target, int initialHealth, CombatArmor armor, boolean floating) {
        track(entity, target, initialHealth, armor, floating, null);
    }

    public void track(LivingEntity entity, Target target, int initialHealth, CombatArmor armor, boolean floating,
                      IntSupplier health) {
        track(entity, target, initialHealth, armor, floating, health, TargetShape.STANDARD);
    }

    public void track(LivingEntity entity, Target target, int initialHealth, CombatArmor armor, boolean floating,
                      IntSupplier health, TargetShape shape) {
        register(entity, target, new TargetDetails(initialHealth, armor, floating, health, shape, false,
                HitFeedbackRoute.COMMON_DAMAGE));
    }

    /** Register a boss that is immune to neutralization independently of its displayed health bar. */
    public void trackBoss(LivingEntity entity, Target target, int initialHealth, CombatArmor armor, boolean floating,
                          IntSupplier health, TargetShape shape) {
        register(entity, target, new TargetDetails(initialHealth, armor, floating, health, shape, true,
                HitFeedbackRoute.COMMON_DAMAGE));
    }

    private void register(LivingEntity entity, Target target, TargetDetails details) {
        if (entity instanceof MobEntity) ActorVisibility.hideMobName(entity);
        targets.put(entity, target);
        targetDetails.put(entity, details);
    }

    /** Selects the legacy shared-damage or custom target route without coupling it to a gun or target name. */
    public void hitFeedbackRoute(LivingEntity entity, HitFeedbackRoute route) {
        var details = targetDetails.get(entity);
        if (details == null) throw new IllegalArgumentException("Entity is not a registered gun target");
        targetDetails.put(entity, details.withHitFeedbackRoute(java.util.Objects.requireNonNull(route)));
    }

    private boolean playsSharedHitConfirmation(LivingEntity entity, CombatStrike strike) {
        var details = targetDetails.get(entity);
        var route = details == null ? HitFeedbackRoute.COMMON_DAMAGE : details.hitFeedbackRoute();
        return route.playsConfirmation(strike.isGun());
    }

    public boolean acceptsNeutralization(LivingEntity entity) {
        var details = targetDetails.get(entity);
        return details != null && !details.neutralizationImmune();
    }

    boolean touchesProjectileSample(LivingEntity target, Vec3d point) {
        return GunHitbox.touches(point, target.getBoundingBox(), target.isBaby(), extendsProjectileHitbox(target));
    }

    boolean extendsProjectileHitbox(LivingEntity target) {
        var details = targetDetails.get(target);
        return details != null && details.shape().extendsAboveBody;
    }

    void cutArmor(LivingEntity entity) {
        var details = targetDetails.get(entity);
        if (details != null && details.armor() != null) details.armor().cut();
    }

    boolean floating(LivingEntity entity) {
        var details = targetDetails.get(entity);
        return details != null && details.floating();
    }

    public int initialHealth(LivingEntity entity) {
        var details = targetDetails.get(entity);
        return details == null ? (int) (entity.getMaxHealth() * 10) : details.birthHealth();
    }

    public int remainingHealth(LivingEntity entity) {
        var details = targetDetails.get(entity);
        return details == null || details.health() == null ? (int) (entity.getHealth() * 10) : details.health().getAsInt();
    }

    public void suspendTarget(LivingEntity entity) {
        targets.remove(entity);
        gunKnockback.cancel(entity);
    }

    public void untrack(LivingEntity entity) {
        suspendTarget(entity);
        targetDetails.remove(entity);
        gunKnockback.remove(entity);
    }

    /** Authored values which are not represented by the target's native attribute. */
    public void gunResistance(LivingEntity target, int percent) { gunKnockback.setResistance(target, percent); }

    public void tickKnockback(net.minecraft.server.world.ServerWorld world) { gunKnockback.tick(world); }

    LivingEntity lightningRodTarget(ServerPlayerEntity player, int samples) {
        var world = player.getWorld();
        var origin = player.getEyePos();
        var step = FunctionLaserEffects.forward(player.getYaw(), player.getPitch()).multiply(0.5);
        double reach = (samples - 1) * 0.5 + 5;
        // The original detector takes the first registered target within five blocks of a sample.
        var candidates = targets.keySet().stream()
                .filter(target -> target.getWorld() == world && target.squaredDistanceTo(origin) <= reach * reach && hittable(target))
                .sorted(Comparator.comparingInt(Entity::getId)).toList();
        var sample = origin;
        for (int index = 0; index < samples; index++, sample = sample.add(step)) {
            for (var enemy : candidates) {
                if (enemy.squaredDistanceTo(sample) <= 25) return enemy;
            }
            if (!penetrable(world.getBlockState(BlockPos.ofFloored(sample)))) return null;
        }
        return null;
    }

    public List<LivingEntity> targets(net.minecraft.server.world.ServerWorld world, Vec3d at, double range) {
        return targets.keySet().stream().filter(entity -> hittable(entity) && entity.getWorld() == world && entity.squaredDistanceTo(at) <= range * range)
                .sorted(Comparator.comparingDouble(entity -> entity.squaredDistanceTo(at))).toList();
    }

    public boolean hittable(LivingEntity enemy) { return enemy.isAlive() && targets.containsKey(enemy) && !shieldBody(enemy); }

    public boolean hit(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike) {
        return hitAt(player, enemy, strike, enemy.getPos());
    }

    boolean hitMelee(ServerPlayerEntity player, LivingEntity enemy, boolean puncher, int force) {
        var target = targets.get(enemy);
        if (target == null || !enemy.isAlive() || shieldBody(enemy) || !mayHit(player, enemy)) return false;
        if (puncher) {
            int push = perks == null ? force : perks.knockback(player, force, false);
            gunKnockback.strikePuncher(enemy, player.getPos(), push);
        }
        ((MobEntityHooks) enemy).zb$withoutNativeKnockback(() ->
                deliver(player, enemy, target, MeleeCombat.HIT, new EntityHitResult(enemy), 0, false));
        return true;
    }

    boolean hitAt(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, Vec3d at) {
        return hitAt(player, enemy, strike, at, null);
    }

    boolean hitAt(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, Vec3d at, Vec3d direction) {
        return hitAt(player, enemy, strike, at, direction, strike.knockbackPower(), true);
    }

    boolean hitAt(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, Vec3d at, Vec3d direction,
                  int force, boolean reverseForGravity) {
        Target target = targets.get(enemy);
        if (target == null || !enemy.isAlive() || shieldBody(enemy) || !mayHit(player, enemy)) return false;
        EntityHitResult contact = direction == null ? new EntityHitResult(enemy, at) : sampledHit(player, enemy, at, direction);
        deliver(player, enemy, target, strike, contact, force, reverseForGravity);
        return true;
    }

    void hitSplash(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, boolean critical) {
        var target = targets.get(enemy);
        if (target == null || !hittable(enemy) || !mayHit(player, enemy)) return;
        deliver(player, enemy, target, strike, new SampledHit(enemy, enemy.getPos(), critical), 0, true);
    }

    /** Applies authored bonus damage even after its owner has left the server. */
    public boolean bonusHit(ServerPlayerEntity shooter, LivingEntity target, CombatStrike.Bonus attack) {
        var current = targets.get(target);
        if (current == null || !target.isAlive() || shieldBody(target) || !mayHit(shooter, target)) return false;
        current.hit(shooter, scaled(attack), new EntityHitResult(target, target.getPos()));
        return true;
    }

    /** Drives registered PL enemy targets through their normal death callbacks. */
    public int debugClearTargets() {
        int affected = 0;
        while (true) {
            int registeredBefore = targets.size();
            affected += DebugTargetClear.dispatch(targets.keySet(), target -> targets.containsKey(target) && target.isAlive()
                            && target.getCommandTags().contains("zb.pl.debug_clear_mob"),
                    target -> {
                        var current = targets.get(target);
                        if (current != null) current.hit(null, new CombatStrike.Bonus(1_000_000),
                                new EntityHitResult(target, target.getPos()));
                    });
            if (targets.size() >= registeredBefore) return affected;
        }
    }

    private void deliver(ServerPlayerEntity player, LivingEntity enemy, Target target, CombatStrike strike, EntityHitResult hit) {
        deliver(player, enemy, target, strike, hit, strike.knockbackPower(), true);
    }

    private void deliver(ServerPlayerEntity player, LivingEntity enemy, Target target, CombatStrike strike,
                         EntityHitResult hit, int force, boolean reverseForGravity) {
        var fee = perks != null && strike.isGun() ? currentFee(player) : null;
        if (fee != null) fee.hit();
        boolean reservedDrop = perks != null && strike.isGun() && perks.hasScheduledDrop(enemy);
        var adjusted = scaled(perks == null ? strike : perks.modify(player, strike, enemy, fee));
        if (strike.isGun()) {
            if (playsSharedHitConfirmation(enemy, strike)) CombatFeedback.gunHit(player, criticalHit(hit));
            int punch = perks == null ? force : perks.knockback(player, force, reverseForGravity);
            if (strike.sourceGun() == Gun.PARALLAX) {
                var details = targetDetails.get(enemy);
                gunKnockback.strikeParallax(enemy, player.getEyePos(), punch, details != null && details.neutralizationImmune());
            } else {
                gunKnockback.strike(enemy, player.getEyePos(), punch);
            }
            ((MobEntityHooks) enemy).zb$withoutNativeKnockback(() -> target.hit(player, adjusted, hit));
        } else {
            target.hit(player, adjusted, hit);
        }
        if (perks != null) perks.afterHit(player, enemy, strike, fee, reservedDrop);
    }

    private GoldThrower.Shot currentFee(ServerPlayerEntity player) {
        return currentShot != null && currentShot.shooter.equals(player.getUuid()) ? currentShot.fee : null;
    }

    GoldThrower.Shot beginShot(ServerPlayerEntity shooter, CombatStrike attack) {
        var fees = perks == null ? null : perks.goldThrower();
        return fees == null ? null : fees.begin(shooter, attack);
    }

    void finishShot(ServerPlayerEntity shooter, GoldThrower.Shot shot, GoldThrower.Volley volley) {
        if (shot != null) perks.goldThrower().finish(shooter, shot, volley);
    }

    public void knockback(Entity target, Vec3d from, int amount) { impulse(target, from, amount); }

    public void trackBarrier(Object owner, Supplier<Vec3d> center, double radius, BiConsumer<CombatStrike, Vec3d> struck) {
        barriers.put(owner, new Barrier(center, radius, struck));
    }

    public void untrackBarrier(Object owner) { barriers.remove(owner); }

    public HeldAmmo heldAmmo(ServerPlayerEntity player) {
        var active = held(player, players.get(player.getUuid()));
        if (active == null) return null;
        configure(player, active);
        return new HeldAmmo(active.gun, active.magazine.ammo(), active.magazine.capacity());
    }

    public HeldAmmo carriedAmmo(ServerPlayerEntity player, Gun family) {
        var armory = players.get(player.getUuid());
        if (armory == null || player.isSpectator()) return null;
        for (var active : armory.slots.values()) {
            if (active.gun.family() != family || !bound(player.getInventory().getStack(active.slot), active)) continue;
            return new HeldAmmo(active.gun, active.magazine.ammo(), active.magazine.capacity());
        }
        return null;
    }

    public float storedAshAbsorption(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        if (armory == null) return 0;
        float sum = 0;
        for (var unit : armory.slots.values()) if (unit.gun.family() == Gun.ASHES_FLAMETHROWER) sum += unit.ashReserve;
        return sum;
    }

    public void addAshAbsorption(ServerPlayerEntity player, Gun gun, float amount) {
        var armory = players.get(player.getUuid());
        if (armory == null) return;
        var unit = armory.slots.values().stream().filter(slot -> slot.gun.family() == Gun.ASHES_FLAMETHROWER)
                .min(Comparator.comparingInt(slot -> slot.gun == gun ? 0 : 1)).orElse(null);
        float current = PlayerAbsorption.amount(player);
        float next = Math.min(player.getMaxHealth(), current + amount);
        if (unit != null) unit.ashReserve = Math.min(60, unit.ashReserve + Math.max(0, current + amount - next) * 0.5f);
        if (next > current) PlayerAbsorption.add(player, next - current);
        else PlayerAbsorption.limit(player, next);
    }

    private void refillAsh(ServerPlayerEntity player, Armory armory) {
        var active = armory.slots.values().stream().filter(slot -> slot.gun.family() == Gun.ASHES_FLAMETHROWER)
                .min(Comparator.comparingInt(slot -> slot.gun == Gun.ASHES_FLAMETHROWER ? 0 : 1)).orElse(null);
        if (active == null) return;
        float current = PlayerAbsorption.amount(player);
        float max = player.getMaxHealth();
        if (current > max) {
            active.ashReserve = Math.min(60, active.ashReserve + (current - max) * 0.5f);
            PlayerAbsorption.limit(player, max);
        } else if (active.ashReserve > 0 && current < max) {
            float used = Math.min(max - current, active.ashReserve);
            PlayerAbsorption.add(player, used);
            active.ashReserve -= used;
        }
    }

    public void refillHeld(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = held(player, armory);
        if (active == null) return;
        configure(player, active);
        active.magazine.refill();
        if (active.gun.family() == Gun.LAMENT) active.healingHits = active.healDelay = 0;
        clearInput(player.getUuid());
        syncStack(player, active);
        syncHud(player, armory, active);
    }

    public void refillAll(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        if (armory == null) return;
        clearInput(player.getUuid());
        for (var gun : armory.slots.values()) {
            configure(player, gun);
            gun.magazine.refill();
            if (gun.gun.family() == Gun.LAMENT) gun.healingHits = gun.healDelay = 0;
            syncStack(player, gun);
        }
        if (!player.isSpectator()) syncHud(player, armory, held(player, armory));
    }

    public void forgetSlot(ServerPlayerEntity player, int slot) {
        var armory = players.get(player.getUuid());
        if (armory == null) return;
        var previous = armory.slots.remove(slot);
        if (armory.shoot == previous) armory.shoot = null;
        if (armory.reload == previous) armory.reload = null;
        if (armory.echo != null && armory.echo.source == previous && previous != null) {
            armory.echo.source = null;
        }
    }

    public void prepareEcho(ServerPlayerEntity player, int slot) {
        var armory = players.get(player.getUuid());
        if (armory != null) armory.echo = new Echo(slot);
    }

    public void clearEcho(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        if (armory != null) armory.echo = null;
    }

    public boolean rightClick(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = selectedGun(player, armory);
        if (active == null) return false;
        if (active.gun == Gun.PARALLAX) beams.requestBeam(player);
        else armory.shoot = active;
        return true;
    }

    boolean beamPulse(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = selectedGun(player, armory);
        if (active == null || active.gun != Gun.PARALLAX || !active.magazine.triggerWithoutAmmo()) return false;
        requestEchoCopy(player, armory, active);
        return true;
    }

    void requestEchoCopy(ServerPlayerEntity player, Gun fired) {
        var armory = players.get(player.getUuid());
        var active = selectedGun(player, armory);
        if (active != null && active.gun == fired) requestEchoCopy(player, armory, active);
    }

    void slow(LivingEntity target, WeaponSlows.Kind kind) { slows.apply(target, kind); }
    public void freezeBulletTarget(LivingEntity target) { slow(target, WeaponSlows.Kind.FROZEN_BULLET); }

    public void dropAction(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = selectedGun(player, armory);
        if (active == null) return;
        if (active.gun.family() == Gun.SUMMER) armory.summerBurst = true;
        else if (active.gun == Gun.RESONANCE && !active.echo) beams.requestResonance(player);
        else if (active.gun == Gun.FUNCTION) laser.request(player);
        else if (active.gun == Gun.PARADOX) paradoxDreams.toggle(player);
    }

    public void swapAction(ServerPlayerEntity player) {
        var active = held(player, players.get(player.getUuid()));
        if (active != null && active.gun == Gun.PARADOX) paradoxDreams.erode(player);
    }

    public void leftClick(ServerPlayerEntity player) {
        var armory = players.get(player.getUuid());
        var active = selectedGun(player, armory);
        if (active != null && active.gun != Gun.PARALLAX) armory.reload = active;
    }

    public void tick(List<ServerPlayerEntity> online) {
        airWaves.tick(targetDetails.keySet());
        seasonal.tick();
        moving.tick(online);
        beams.tick(online, this::selectedType);
        slows.tick();
        laser.tick(online, this::selectedType);
        paradoxDreams.tick();
        paradoxShots.tick();
        for (var player : online) {
            var armory = players.get(player.getUuid());
            var selected = selectedGun(player, armory);
            boolean holdingMachinegun = selected != null && (selected.gun == Gun.MACHINEGUN || selected.gun == Gun.ULTIMATE_MACHINEGUN);
            updateMachinegunSpeed(player, holdingMachinegun && combatant.test(player));
            if (armory == null || player.isSpectator()) continue;
            refillAsh(player, armory);
            for (var active : armory.slots.values()) tickGun(player, armory, active);
            if (armory.echo != null && armory.echo.copied != null && RangedSkill.of(player.getInventory().getStack(armory.echo.slot)) == RangedSkill.ECHO) {
                var copied = armory.echo.copied;
                tickGun(player, armory, copied);
                if (copied.magazine.loaded() == 0 && copied.magazine.ammo() > 0) reload(player, copied);
            }
            if (selected != null && !casting(player) && armory.shoot == selected && selected.magazine.fire() == GunMagazine.Fire.SHOT) {
                if (selected.extraRounds() > 0) {
                    selected.burst = selected.gun == Gun.PARADOX && paradoxDreams.powered(player) ? 10 : selected.extraRounds();
                    selected.burstDelay = selected.burstDelay();
                }
                fire(player, armory, selected, false);
            }
            if (selected != null && !casting(player) && armory.reload == selected) reload(player, selected);
            if (selected != null && armory.summerBurst && selected.gun.family() == Gun.SUMMER) releaseSummer(player, armory, selected);
            armory.summerBurst = false;
            if (selected != null && !selected.echo && selected.gun.oxidationThreshold() > 0 && selected.fired >= selected.gun.oxidationThreshold()) {
                selected = oxidize(player, armory, selected);
            }
            tickEmptyReminder(player, armory, selected);
            armory.shoot = null;
            armory.reload = null;
            armory.slots.values().forEach(active -> syncStack(player, active));
            if (armory.echo != null && armory.echo.copied != null) syncStack(player, armory.echo.copied);
            syncHud(player, armory, selected);
            if (selected != null && selected.gun.family() == Gun.SUMMER && !selected.magazine.reloading()) summerReadout(player, selected);
            else if (selected != null && selected.gun == Gun.PARADOX && !selected.magazine.reloading()) paradoxDreams.hud(player);
            else if (selected != null && selected.gun.family() == Gun.ASHES_FLAMETHROWER && !selected.magazine.reloading()) {
                float bank = selected.echo && armory.echo.source != null ? armory.echo.source.ashReserve : selected.ashReserve;
                actionBar.show(player, WEAPON_CHARGE, Text.literal("[\uF032] " + (int) bank).formatted(Formatting.DARK_GRAY));
            }
        }
        if (perks != null) perks.finishShooting();
    }

    private static void updateMachinegunSpeed(ServerPlayerEntity player, boolean applies) {
        var speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed == null || applies == speed.hasModifier(MACHINEGUN_SPEED)) return;
        if (applies) {
            speed.addTemporaryModifier(new EntityAttributeModifier(MACHINEGUN_SPEED, 0.5,
                    EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else {
            speed.removeModifier(MACHINEGUN_SPEED);
        }
    }

    private static void tickEmptyReminder(ServerPlayerEntity player, Armory armory, ActiveGun selected) {
        if (armory.lastSelection != selected) {
            armory.lastSelection = selected;
            armory.emptyMessageDelay = 0;
        }
        if (selected == null || selected.magazine.ammo() > 0) {
            armory.emptyMessageDelay = 0;
            return;
        }
        if (armory.emptyMessageDelay == 0) armory.emptyMessageDelay = 100;
        else if (--armory.emptyMessageDelay == 0) {
            player.sendMessage(Text.translatable("zb.item.gun.tellraw.1"), false);
            armory.emptyMessageDelay = 100;
        }
    }

    boolean holdsResonance(ServerPlayerEntity player) {
        var active = held(player, players.get(player.getUuid()));
        return active != null && active.gun == Gun.RESONANCE;
    }

    boolean showingReload(ServerPlayerEntity player) {
        var active = held(player, players.get(player.getUuid()));
        return active != null && active.magazine.reloading();
    }

    private Gun selectedType(ServerPlayerEntity player) {
        var equipped = selectedGun(player, players.get(player.getUuid()));
        return equipped == null ? null : equipped.gun;
    }

    private boolean casting(ServerPlayerEntity player) { return beams.casting(player) || laser.windingUp(player); }

    private void tickGun(ServerPlayerEntity player, Armory armory, ActiveGun active) {
        configure(player, active);
        active.magazine.tick();
        if (active.healDelay > 0 && --active.healDelay == 0) {
            if (active.healingHits > 0) {
                player.heal(active.healingHits * 1.5f);
                GunPresentation.lamentHeal(particles, player);
            }
            active.healingHits = 0;
        }
        if (active.burst <= 0 || --active.burstDelay != 0) return;
        active.burst--;
        active.burstDelay = active.burstDelay();
        var stack = player.getInventory().getStack(active.slot);
        boolean canFinishBurst = active.blueprint == null || selectedGun(player, armory) == active;
        if (canFinishBurst && bound(stack, active) && !casting(player) && active.magazine.extraShot()) {
            fire(player, armory, active, true);
        } else if (active.blueprint != null) {
            active.burst = 0;
        }
    }

    private void configure(ServerPlayerEntity player, ActiveGun gun) {
        gun.magazine.configure(hasPerk(player, WeaponPerks.Kind.DOUBLE_AMMO), hasPerk(player, WeaponPerks.Kind.QUICK_FIRE));
        if (gun.gun == Gun.PARADOX) {
            boolean dream = paradoxDreams.powered(player);
            gun.magazine.kinetics(dream ? 10 : gun.gun.shotIntervalTicks(), dream ? 10 : gun.gun.reloadTicks());
        }
    }

    private ActiveGun oxidize(ServerPlayerEntity player, Armory armory, ActiveGun active) {
        var next = active.gun.oxidize();
        var replacement = new ActiveGun(active.slot, next, active.magazine.evolve(next), false);
        armory.slots.put(active.slot, replacement);
        player.getInventory().setStack(active.slot, next.createItem());
        return replacement;
    }

    private void releaseSummer(ServerPlayerEntity player, Armory armory, ActiveGun active) {
        if (active.heat <= 0) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.PLAYERS, 0.6f, 0.5f);
            return;
        }
        if (active.magazine.reloading()) return;
        int[] pellets = SummerBurst.damage(active.heat, active.gun.damageTenths());
        active.heat = 0;
        active.magazine.resetShotCooldown();
        requestEchoCopy(player, armory, active);
        GunPresentation.report(player, active.gun, false);
        var random = player.getRandom();
        int yaw = (int) Math.floor(player.getYaw() * 100);
        int pitch = (int) Math.floor(player.getPitch() * 100);
        armory.shots += pellets.length;
        if (perks != null) perks.shooting(player, active.gun);
        for (int damage : pellets) {
            int x, y;
            do {
                x = random.nextBetween(-500, 500);
                y = random.nextBetween(-500, 500);
            } while (x * x + y * y > 250_000);
            var direction = Vec3d.fromPolar(Math.clamp(pitch + y, -9000, 9000) * 0.01f, (yaw + x) * 0.01f);
            oneShot(player, () -> traverse(player, active.gun, new GunRayAim(direction, direction), damage, null, -1));
        }
    }

    private void summerReadout(ServerPlayerEntity player, ActiveGun active) {
        if (active.heat <= 0) return;
        var key = Text.keybind("key.drop").styled(style -> style.withBold(true).withColor(0xff8900));
        var line = Text.literal("[\uF031] ").formatted(Formatting.YELLOW)
                .append(Text.literal(Integer.toString(active.heat)).withColor(0xff8900)).append(" ")
                .append(Text.translatable("zb.item.gun.season_summer.actionbar.release", key).formatted(Formatting.YELLOW, Formatting.BOLD));
        actionBar.show(player, WEAPON_CHARGE, line);
    }

    private void spawnAt(ServerPlayerEntity player, net.minecraft.particle.ParticleEffect effect, int count, double spread) {
        particles.weapon(player.getWorld(), effect, true, false, player.getX(), player.getY() + 1, player.getZ(),
                count, spread, spread, spread, 0);
    }

    private void requestEchoCopy(ServerPlayerEntity player, Armory armory, ActiveGun source) {
        var echo = armory.echo;
        if (source.echo || echo == null || source == echo.source) return;
        if (RangedSkill.of(player.getInventory().getStack(echo.slot)) != RangedSkill.ECHO) return;
        if (echo.copied != null && (echo.copied.magazine.busy() || echo.copied.burst > 0)) return;
        int previousClip = echo.copied == null ? 0 : echo.copied.magazine.loaded();
        echo.source = source;
        var magazine = new GunMagazine(source.magazine, previousClip);
        var blueprint = source.blueprint;
        echo.copied = new ActiveGun(echo.slot, source.gun, magazine, true, blueprint);
        player.getInventory().setStack(echo.slot, RangedSkill.ECHO.copyGun(blueprint == null ? source.gun.createItem() : blueprint.item()));
        syncStack(player, echo.copied);
    }

    private static ActiveGun selectedGun(ServerPlayerEntity player, Armory armory) {
        if (armory != null && !player.isSpectator() && armory.echo != null && armory.echo.slot == player.getInventory().getSelectedSlot()
                && RangedSkill.of(player.getMainHandStack()) == RangedSkill.ECHO) return armory.echo.copied;
        return held(player, armory);
    }

    private static boolean bound(ItemStack stack, ActiveGun active) {
        return active.echo ? RangedSkill.of(stack) == RangedSkill.ECHO : Gun.of(stack) == active.gun;
    }

    private static ActiveGun held(ServerPlayerEntity player, Armory armory) {
        if (player.isSpectator() || armory == null) return null;
        var active = armory.slots.get(player.getInventory().getSelectedSlot());
        return active != null && active.gun == Gun.of(player.getMainHandStack()) ? active : null;
    }

    private static void reload(ServerPlayerEntity player, ActiveGun active) {
        if (active.magazine.startReload()) {
            player.playSoundToPlayer(SoundEvents.ENTITY_HORSE_GALLOP, SoundCategory.RECORDS, 1, 0);
        }
    }

    private void syncStack(ServerPlayerEntity player, ActiveGun active) {
        var item = player.getInventory().getStack(active.slot);
        if (!bound(item, active)) return;
        if (!active.echo && active.gun == Gun.PARADOX) {
            String mode = paradoxDreams.dreaming(player) ? "paradox_dream" : "paradox";
            var lore = GunItemText.forGun(mode).lore();
            var presentation = new net.minecraft.component.type.LoreComponent(lore);
            if (!presentation.equals(item.get(net.minecraft.component.DataComponentTypes.LORE))) item.set(net.minecraft.component.DataComponentTypes.LORE, presentation);
        }
        int count = Math.max(active.magazine.loaded(), 1);
        int damage = !active.echo && active.gun == Gun.RESONANCE ? beams.resonanceDurability(player, active.magazine.displayDamage())
                : active.magazine.displayDamage();
        if (item.getCount() != count || item.getDamage() != damage) {
            item.setCount(count);
            item.setDamage(damage);
            player.getInventory().markDirty();
        }
    }

    private void syncHud(ServerPlayerEntity player, Armory armory, ActiveGun selected) {
        var magazine = selected == null ? null : selected.magazine;
        int level = magazine == null ? 0 : magazine.ammo();
        float progress = magazine == null ? 0 : magazine.reloading() ? 1 : magazine.progress();
        String caption = magazine == null ? "" : magazine.reloading() ? "zb.item.gun.actionbar.1"
                : magazine.ammo() == 0 ? "zb.item.gun.actionbar.2" : "";
        if (!caption.isEmpty()) actionBar.show(player, WEAPON_STATUS, Text.translatable(caption));
        var hud = new Hud(progress, level);
        if (hud.equals(armory.hud)) return;
        player.experienceProgress = Math.min(progress, Math.nextDown(1.0f));
        player.setExperienceLevel(level);
        armory.hud = hud;
    }

    private void fire(ServerPlayerEntity player, Armory armory, ActiveGun active, boolean burst) {
        if (!burst && active.gun != Gun.PARADOX) requestEchoCopy(player, armory, active);
        Gun gun = active.gun;
        Gun family = gun.family();
        if (family == Gun.COPPER_GUN) CopperShotEffects.sound(player, gun);
        else if (active.blueprint == null) GunPresentation.report(player, gun, burst);
        else active.blueprint.play(player);
        Vec3d look = player.getRotationVec(1);
        if (family == Gun.COPPER_GUN && !active.echo) active.fired++;
        if (family == Gun.SUMMER) active.heat++;
        GoldThrower.Volley volley = usesVolley(family) && hasPerk(player, WeaponPerks.Kind.GOLD_THROWER) ? new GoldThrower.Volley() : null;
        if (active.blueprint != null) {
            var roll = active.blueprint;
            armory.shots += roll.pellets();
            for (var aim : roll.aim(player.getEyePos(), player.getYaw(), player.getPitch(), player.getRandom())) {
                trace(player, gun, aim, roll.damageTenths(), roll, -1, volley);
            }
        } else if (family == Gun.COPPER_GUN) {
            var directions = CopperShotEffects.directions(player, gun);
            armory.shots += directions.size();
            for (int beam = 0; beam < directions.size(); beam++) {
                trace(player, gun, directions.get(beam), gun.damageTenths(), null, beam, volley);
            }
            CopperShotEffects.afterFire(player, gun);
        } else if (family == Gun.FUNCTION) {
            var random = player.getRandom();
            armory.shots += 3;
            for (int index = 0; index < 3; index++) {
                var direction = Vec3d.fromPolar(Math.clamp(player.getPitch() + random.nextBetween(-500, 500) / 100f, -90, 90),
                        player.getYaw() + random.nextBetween(-500, 500) / 100f);
                trace(player, gun, direction, volley);
            }
        } else if (family == Gun.PARADOX) {
            armory.shots++;
            paradoxShots.fire(player, paradoxDreams.powered(player));
        } else if (MovingGunShots.hasProjectile(family)) {
            armory.shots += family == Gun.RESONANCE ? 5 : 1;
            moving.fire(player, gun, enemy -> {
                if (family == Gun.RESONANCE && allowsWeaponCharge(enemy)) beams.chargedByHit(player);
            });
        } else if (family == Gun.SHOTGUN || family == Gun.DOUBLE_SHOTGUN || family == Gun.RAINBOW_SHOTGUN) {
            boolean rainbow = family == Gun.RAINBOW_SHOTGUN;
            double[][] offsets = rainbow ? RAINBOW_SHOTGUN_OFFSETS : SHOTGUN_OFFSETS;
            int color = rainbow ? player.getRandom().nextInt(7) : -1;
            Vec3d eye = player.getEyePos();
            armory.shots += offsets.length;
            for (double[] offset : offsets) {
                var aim = GunRayAim.spread(eye, player.getYaw(), player.getPitch(), offset[0], offset[1]);
                trace(player, gun, aim, gun.damageTenths(), null, color, volley);
            }
        } else if (family == Gun.SOUL_FLAMETHROWER) {
            var random = player.getRandom();
            int particles = random.nextBetween(1, 3);
            armory.shots += particles;
            for (int index = 0; index < particles; index++) {
                float yaw = player.getYaw() + random.nextBetween(-750, 750) / 100f;
                float tilt = player.getPitch() + random.nextBetween(-750, 750) / 100f;
                trace(player, gun, Vec3d.fromPolar(tilt, yaw), volley);
            }
        } else {
            armory.shots++;
            var aim = GunRayAim.straight(player.getEyePos(), player.getYaw(), player.getPitch());
            if (trace(player, gun, aim, gun.damageTenths(), null, -1, null) && family == Gun.LAMENT) active.healingHits++;
        }
        if (perks != null) {
            perks.shooting(player, gun);
            if (volley != null && perks.goldThrower() != null) perks.goldThrower().finishVolley(player, volley);
        }
        if (active.magazine.loaded() == 0 && family == Gun.LAMENT) active.healDelay = 5;
        if (active.magazine.loaded() == 0) reload(player, active);
    }

    private static boolean usesVolley(Gun family) {
        return switch (family) {
            case BLUEPRINT, COPPER_GUN, FUNCTION, RAINBOW_SHOTGUN, SHOTGUN, DOUBLE_SHOTGUN, SOUL_FLAMETHROWER -> true;
            default -> false;
        };
    }

    private boolean trace(ServerPlayerEntity player, Gun gun, Vec3d direction, GoldThrower.Volley volley) {
        return trace(player, gun, direction, gun.damageTenths(), null, -1, volley);
    }

    private boolean trace(ServerPlayerEntity player, Gun gun, Vec3d direction, int baseDamage, BlueprintRoll blueprint,
                          int trailVariant, GoldThrower.Volley volley) {
        return trace(player, gun, new GunRayAim(direction, direction), baseDamage, blueprint, trailVariant, volley);
    }

    private boolean trace(ServerPlayerEntity player, Gun gun, GunRayAim aim, int baseDamage, BlueprintRoll blueprint,
                          int trailVariant, GoldThrower.Volley volley) {
        var fee = beginShot(player, blueprint == null ? gun : blueprint);
        boolean hit = oneShot(player, true, fee, () -> traverse(player, gun, aim, baseDamage, blueprint, trailVariant));
        finishShot(player, fee, volley);
        return hit;
    }

    private boolean traverse(ServerPlayerEntity player, Gun gun, GunRayAim aim, int baseDamage, BlueprintRoll blueprint, int trailVariant) {
        var world = player.getWorld();
        var family = gun.family();
        Vec3d direction = aim.forward();
        Vec3d firstDirection = aim.first();
        if (family == Gun.MUSIC_GUN) return MusicGunRay.trace(this, player, gun, aim, particles);
        Vec3d origin = player.getEyePos();
        int steps = blueprint == null ? gun.halfBlockRange() : blueprint.halfSteps();
        boolean magnetic = magnetized(player);
        GunRayAim.Rotation rotation = magnetic ? GunRayAim.facing(origin, firstDirection) : null;
        Vec3d limit = origin.add(direction.multiply(steps * 0.5));
        // Include horizontal selector padding and bodies below the giant contact zone.
        Vec3d firstSample = origin.add(firstDirection.multiply(0.5));
        Box bounds = magnetic ? new Box(origin, origin).expand(steps * 0.5 + 4.5)
                : new Box(origin, limit).union(new Box(origin, firstSample)).expand(0.5, 4, 0.5);
        var candidates = world.getOtherEntities(player, bounds,
                entity -> entity instanceof LivingEntity alive && hittable(alive) && mayHit(player, alive));
        int remainingPierces = gun.pierce();
        Set<Entity> struck = remainingPierces > 0 ? new HashSet<>() : Set.of();
        boolean struckAny = false;
        boolean airGun = family == Gun.AIR_GUN;
        boolean sampleBarriers = airGun || magnetic;
        var barrier = sampleBarriers ? null : nearestBarrier(origin, direction, steps * 0.5);
        Vec3d current = origin;
        Vec3d trailStart = origin;
        int trailStep = 0;
        for (int step = 0; step < steps; step++) {
            BlockPos cell = BlockPos.ofFloored(current);
            if (!world.isChunkLoaded(cell)) {
                if (!magnetic && step > trailStep) {
                    Vec3d lastLoaded = origin.add(direction.multiply((step - 1) * 0.5));
                    renderTrail(player, gun, blueprint, trailVariant, trailStart, lastLoaded, direction, trailStep, step - 1);
                }
                break;
            }
            Vec3d contactDirection = step == 0 ? firstDirection : direction;
            Vec3d front = magnetic ? current.add(contactDirection.multiply(0.5)) : origin.add(direction.multiply((step + 1) * 0.5));
            Vec3d sample = step == 0 ? firstSample : front;
            if (magnetic) {
                if (blueprint == null) renderTrail(player, gun, null, trailVariant, current, current, contactDirection, step, step);
                else blueprint.traceSample(particles, player, current, step);
                // This probe keeps its incoming direction. The turn moves the ray and takes effect on the next probe.
                rotation = steerMagnetic(candidates, current, rotation);
            }
            boolean blocked = WeaponBlocks.obstructs(world, current, sample);
            if (sampleBarriers && !blocked) {
                var shield = barrierAt(sample);
                if (shield != null) {
                    if (!magnetic) renderTrail(player, gun, blueprint, trailVariant, trailStart, current, direction, trailStep, step);
                    if (airGun) airWaves.add(player, current, contactDirection, gun);
                    strikeBarrier(player, blueprint == null ? gun : blueprint, shield, current);
                    return family != Gun.LAMENT || struckAny;
                }
            }
            if (barrier != null && barrier.distance() <= (step + 1) * 0.5) {
                var contact = origin.add(direction.multiply(barrier.distance()));
                if (!blocked || !WeaponBlocks.obstructs(world, current, contact)) {
                    renderTrail(player, gun, blueprint, trailVariant, trailStart, current, direction, trailStep, step);
                    strikeBarrier(player, blueprint == null ? gun : blueprint, barrier.barrier(), contact);
                    return family != Gun.LAMENT || struckAny;
                }
            }
            var victim = blocked ? null : sampleTarget(candidates, struck, sample);
            if (victim != null && contactOnly(victim)) {
                if (family == Gun.MAGNUM) GunPresentation.magnumImpact(particles, world, sample);
                touchContactTarget(player, victim, blueprint == null ? gun : blueprint, sample);
                victim = null;
            }
            if (victim != null) {
                if (!magnetic) renderTrail(player, gun, blueprint, trailVariant, trailStart, current, direction, trailStep, step);
                if (airGun) airWaves.add(player, current, contactDirection, gun);
                strike(player, gun, sampledHit(player, victim, sample, contactDirection), baseDamage,
                        blueprint, step + 1);
                if (family != Gun.LAMENT || allowsWeaponCharge(victim)) struckAny = true;
                if (remainingPierces-- == 0) return struckAny;
                struck.add(victim);
                trailStart = front;
                trailStep = step + 1;
            } else if (blocked || step + 1 == steps) {
                if (!magnetic) renderTrail(player, gun, blueprint, trailVariant, trailStart, current, direction, trailStep, step);
                return struckAny;
            }
            if (magnetic) {
                direction = rotation.forward();
                current = current.add(direction.multiply(0.5));
            } else {
                current = front;
            }
        }
        return struckAny;
    }

    private LivingEntity sampleTarget(List<Entity> candidates, Set<Entity> struck, Vec3d point) {
        for (var entity : candidates) {
            if (entity instanceof LivingEntity target && !struck.contains(entity) && hittable(target)
                    && touchesProjectileSample(target, point)) return target;
        }
        return null;
    }

    private EntityHitResult sampledHit(ServerPlayerEntity player, LivingEntity victim, Vec3d point, Vec3d direction) {
        var details = targetDetails.get(victim);
        boolean giantHead = details != null && details.shape().giantHead;
        // Judge the inclined-shot exception against the target that this bullet reached.
        boolean rising = MathHelper.floor(player.getPitch() * 10.0) <= -50
                && !GunHitbox.suppressesRisingHeadshot(victim.getPos(), player.getEyePos(), player.getRotationVec(1));
        boolean critical = rising || GunHitbox.headshot(point, direction, victim.getBoundingBox(), victim.isBaby(), giantHead);
        return new SampledHit(victim, point, critical);
    }

    /** Uses the sampled result when the ray has already resolved the target's head. */
    public static boolean criticalHit(EntityHitResult contact) {
        Entity target = contact.getEntity();
        return criticalHit(contact, target.getEyeY() - target.getHeight() * 0.13);
    }

    public static boolean criticalHit(EntityHitResult contact, double fallbackHeight) {
        return contact instanceof SampledHit sample ? sample.critical : contact.getPos().y >= fallbackHeight;
    }

    private static final class SampledHit extends EntityHitResult {
        private final boolean critical;

        SampledHit(LivingEntity victim, Vec3d point, boolean critical) {
            super(victim, point);
            this.critical = critical;
        }
    }

    private void renderTrail(ServerPlayerEntity player, Gun gun, BlueprintRoll blueprint, int variant,
                                    Vec3d from, Vec3d to, Vec3d direction, int startStep, int endStep) {
        if (gun.family() == Gun.COPPER_GUN) CopperShotEffects.trail(particles, player.getWorld(), gun, variant, from, to, direction, startStep * 0.5);
        else if (blueprint == null) GunTrails.renderSamples(particles, player.getWorld(), gun, from, direction, startStep, endStep, variant);
        else blueprint.trace(particles, player, from, direction, startStep, endStep);
    }

    boolean interceptBarrierAt(ServerPlayerEntity player, CombatStrike strike, Vec3d probe, Vec3d cueAt) {
        var barrier = barrierAt(probe);
        if (barrier == null) return false;
        strikeBarrier(player, strike, barrier, cueAt);
        return true;
    }

    Barrier barrierAt(Vec3d probe) {
        for (var barrier : barriers.values()) if (barrier.covers(probe)) return barrier;
        return null;
    }

    List<Barrier> barriersAt(Vec3d probe) {
        return barriers.isEmpty() ? List.of() : barriers.values().stream().filter(barrier -> barrier.covers(probe)).toList();
    }

    boolean shieldBody(LivingEntity target) { return barriers.containsKey(target); }

    ParticleAudience particles() { return particles; }

    boolean hasPerk(ServerPlayerEntity player, WeaponPerks.Kind kind) { return perks != null && perks.has(player, kind); }

    boolean contactOnly(LivingEntity target) { return targetRules.contactOnly().test(target); }

    boolean allowsWeaponCharge(LivingEntity target) { return !targetRules.noWeaponCharge().test(target); }

    boolean touchContactTarget(ServerPlayerEntity player, LivingEntity enemy, CombatStrike strike, Vec3d at) {
        if (!contactOnly(enemy)) return false;
        var target = targets.get(enemy);
        if (target != null && enemy.isAlive() && mayHit(player, enemy)) {
            var fee = currentFee(player);
            if (fee != null) fee.hit();
            var hit = new EntityHitResult(enemy, at);
            if (playsSharedHitConfirmation(enemy, strike)) CombatFeedback.gunHit(player, criticalHit(hit));
            target.hit(player, scaled(strike), hit);
        }
        return true;
    }

    void strikeBarrier(ServerPlayerEntity player, CombatStrike strike, Barrier barrier, Vec3d at) {
        var fee = currentFee(player);
        if (fee != null) fee.hit();
        barrier.struck().accept(strike, at);
    }

    private BarrierContact nearestBarrier(Vec3d from, Vec3d direction, double distance) {
        Barrier nearest = null;
        for (var barrier : barriers.values()) {
            double entry = barrier.entry(from, direction);
            if (entry >= 0 && entry <= distance) {
                nearest = barrier;
                distance = entry;
            }
        }
        return nearest == null ? null : new BarrierContact(nearest, distance);
    }

    private record BarrierContact(Barrier barrier, double distance) {}

    private void strike(ServerPlayerEntity shooter, Gun gun, EntityHitResult hit, int baseDamage,
                        BlueprintRoll blueprint, int halfSteps) {
        if (!(hit.getEntity() instanceof LivingEntity victim)) return;
        var tracked = targets.get(victim);
        if (tracked == null) return;
        var family = gun.family();
        if (family == Gun.ZAPPER) {
            int limit = hasPerk(shooter, WeaponPerks.Kind.LIGHTNING_BULLET) ? 5 : 3;
            hitNearby(shooter, victim, gun, 5, limit);
        } else if (family == Gun.MAGNUM) {
            GunPresentation.magnumImpact(particles, shooter.getWorld(), hit.getPos());
            hitNearby(shooter, victim, gun, 1.5, 2);
        }
        int damage = seasonal.adjust(shooter, gun, victim, baseDamage, criticalHit(hit));
        CombatStrike strike = blueprint != null ? blueprint : damage == gun.damageTenths() ? gun : new CombatStrike.ModifiedGun(gun, damage);
        if (victim.isAlive()) {
            if (family == Gun.RAINBOW_SNIPER) {
                strike = new CombatStrike.ModifiedGun(gun, damage, 100 + halfSteps * 5 / 4);
            }
            deliver(shooter, victim, tracked, strike, hit);
            if (family == Gun.FUNCTION && allowsWeaponCharge(victim)) laser.hit(shooter);
        }
    }

    private void hitNearby(ServerPlayerEntity shooter, LivingEntity primary, Gun gun, double radius, int limit) {
        var nearby = targets(shooter.getWorld(), primary.getPos(), radius).stream()
                .filter(target -> target != primary && remainingHealth(target) > 0).limit(limit).toList();
        for (var neighbor : nearby) {
            var target = targets.get(neighbor);
            if (target == null || !neighbor.isAlive()) continue;
            Vec3d at = neighbor.getPos();
            if (!touchContactTarget(shooter, neighbor, gun, at)) {
                deliver(shooter, neighbor, target, gun, new SampledHit(neighbor, at, false));
            }
        }
    }

    boolean magnetized(ServerPlayerEntity player) { return perks != null && perks.magnetic(player); }

    GunRayAim.Rotation steerMagnetic(List<? extends Entity> candidates, Vec3d at, GunRayAim.Rotation rotation) {
        var closest = magneticTarget(candidates, at);
        return closest == null ? rotation : magneticAim(at, closest);
    }

    LivingEntity magneticTarget(List<? extends Entity> candidates, Vec3d at) {
        LivingEntity closest = null;
        double closestDistance = 9;
        for (var entity : candidates) {
            if (!(entity instanceof LivingEntity body) || !hittable(body) || shieldBody(body)) continue;
            double distance = body.squaredDistanceTo(at);
            if (distance > closestDistance || distance == closestDistance && closest != null) continue;
            closest = body;
            closestDistance = distance;
        }
        return closest;
    }

    static GunRayAim.Rotation magneticAim(Vec3d at, LivingEntity target) {
        int feet = MathHelper.floor(target.getY() * 1000);
        int eyes = MathHelper.floor(target.getEyeY() * 1000);
        double middle = Math.floorDiv(feet + eyes, 2) * 0.001;
        return GunRayAim.lookAt(at, new Vec3d(target.getX(), middle, target.getZ()));
    }

    static void impulse(Entity victim, Vec3d from, int amount) {
        if (amount == 0 || !(victim instanceof MobEntity mob) || mob.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE) == null) return;
        double resistance = mob.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE);
        if (resistance >= 1 || victim.getCommandTags().contains("cantpuncher")) return;
        var direction = victim.getPos().subtract(from).multiply(1, 0, 1).normalize();
        mob.addVelocity(direction.multiply((1 - resistance) * amount / 1000));
    }

    record Barrier(Supplier<Vec3d> center, double radius, BiConsumer<CombatStrike, Vec3d> struck) {
        boolean covers(Vec3d point) { return center.get().squaredDistanceTo(point) <= radius * radius; }

        double entry(Vec3d from, Vec3d direction) {
            Vec3d offset = from.subtract(center.get());
            double radial = offset.lengthSquared() - radius * radius;
            if (radial <= 0) return 0;
            double toward = -offset.dotProduct(direction);
            double discriminant = toward * toward - radial;
            return toward <= 0 || discriminant < 0 ? -1 : toward - Math.sqrt(discriminant);
        }
    }

    private record Hud(float progress, int level) {}

    private static final class Accuracy {
        final UUID shooter;
        final GoldThrower.Shot fee;
        boolean hit, head;

        Accuracy(UUID shooter, GoldThrower.Shot fee) {
            this.shooter = shooter;
            this.fee = fee;
        }
    }

    private static final class Armory {
        final Map<Integer, ActiveGun> slots = new HashMap<>();
        final Map<Gun, Gun> upgrades = new EnumMap<>(Gun.class);
        ActiveGun shoot, reload, lastSelection;
        Echo echo;
        boolean summerBurst;
        int shots, hits, headshots, emptyMessageDelay;
        Hud hud;
    }

    private static final class Echo {
        final int slot;
        ActiveGun source, copied;

        Echo(int slot) { this.slot = slot; }
    }

    private static final class ActiveGun {
        final int slot;
        final Gun gun;
        final GunMagazine magazine;
        final boolean echo;
        final BlueprintRoll blueprint;
        int burst, burstDelay, fired, healingHits, healDelay, heat;
        float ashReserve;

        private ActiveGun(int slot, Gun gun, BlueprintRoll blueprint) {
            this(slot, gun, blueprint == null ? new GunMagazine(gun) : new GunMagazine(blueprint), false, blueprint);
        }

        private ActiveGun(int slot, Gun gun, GunMagazine magazine, boolean echo) { this(slot, gun, magazine, echo, null); }

        private ActiveGun(int slot, Gun gun, GunMagazine magazine, boolean echo, BlueprintRoll blueprint) {
            this.slot = slot;
            this.gun = gun;
            this.magazine = magazine;
            this.echo = echo;
            this.blueprint = blueprint;
        }

        int extraRounds() { return blueprint == null ? gun.extraRounds() : blueprint.additional(); }
        int burstDelay() { return blueprint == null ? gun.burstDelay() : blueprint.delay() + 1; }
    }
}
