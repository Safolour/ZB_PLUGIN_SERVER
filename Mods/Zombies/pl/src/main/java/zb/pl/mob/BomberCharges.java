package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ActorVisibility;
import zb.pl.economy.MatchEconomy;
import zb.pl.element.ElementalReactions;
import zb.pl.mob.boss.UltimateChaos;
import zb.pl.player.MapHazardDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.CombatFeedback;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Thrown charges and their delayed, shootable explosives. These never damage map blocks. */
final class BomberCharges implements UltimateChaos.Charges {
    private static final String TAG = "zb.pl.bomber_charge";
    private static final DustParticleEffect WARNING = new DustParticleEffect(0xffff0000, 1);
    private static final Set<Integer> THROW_FLASH = Set.of(5, 10, 14, 17, 19, 20);
    private static final Set<Integer> BURST_FLASH = Set.of(9, 22, 34, 45, 55, 64, 72, 79, 85, 90, 94, 97, 99);
    private enum Style {
        THROW, BURST, ULTIMATE_SCATTER, ULTIMATE_AIMED, REMAINS;

        boolean chaos() { return this == ULTIMATE_SCATTER || this == ULTIMATE_AIMED; }
    }

    private final ServerWorld world;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final RemainsBombEffects remains;
    private final ObjIntConsumer<ServerPlayerEntity> bomberDamage;
    private final ObjIntConsumer<ServerPlayerEntity> ultimateDamage;
    private final List<Flight> flying = new ArrayList<>();
    private final List<Charge> planted = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();
    private final Set<UUID> hasSeenHint = new HashSet<>();

    BomberCharges(ServerWorld world, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                   ElementalReactions elements, MapHazardDamage.Router damage, ObjIntConsumer<ServerPlayerEntity> ultimateDamage) {
        this.world = world;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        remains = new RemainsBombEffects(world, elements, damage);
        bomberDamage = damage.source(MapHazardDamage.Hazard.BOMBER_TNT);
        this.ultimateDamage = ultimateDamage;
    }

    void throwAt(LivingEntity owner, ServerPlayerEntity target) {
        var feet = owner.getPos();
        var origin = feet.add(0, 1.5, 0);
        var velocity = ItemBallistics.velocity(feet, target.getPos().add(0, 1, 0), 25);
        throwItem(origin, velocity, Style.THROW);
        full(ParticleTypes.CRIT, origin, 30, 0.2, 0);
        sound(SoundEvents.ENTITY_SNOWBALL_THROW, feet, 2, 1);
    }

    void throwRemains(LivingEntity owner, ServerPlayerEntity target) {
        var feet = owner.getPos();
        var origin = feet.add(0, 1.5, 0);
        var velocity = ItemBallistics.velocity(feet, target.getPos().add(0, 1, 0), 25);
        var variant = RemainsBombEffects.Variant.values()[world.getRandom().nextInt(4)];
        throwItem(origin, velocity, Style.REMAINS, variant);
        full(ParticleTypes.CRIT, origin, 30, 0.2, 0);
        sound(SoundEvents.ENTITY_SNOWBALL_THROW, feet, 2, 1);
        sound(SoundEvents.ENTITY_BLAZE_SHOOT, feet, 1.5f, 1);
    }

    void burst(LivingEntity owner) {
        var feet = owner.getPos();
        var origin = feet.add(0, 1.5, 0);
        var random = world.getRandom();
        for (int index = 0; index < 2; index++) {
            var velocity = new Vec3d(random.nextBetween(-10000, 10000) * 0.0000375, 0.3,
                    random.nextBetween(-10000, 10000) * 0.0000375);
            throwItem(origin, velocity, Style.BURST);
            full(ParticleTypes.CRIT, origin, 2, 0.2, 0);
            sound(SoundEvents.ENTITY_SNOWBALL_THROW, feet, 2, 1);
        }
        owner.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        owner.equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    @Override public void scatter(LivingEntity boss) {
        var at = boss.getPos();
        var origin = at.add(0, 1.5, 0);
        var random = world.getRandom();
        var velocity = new Vec3d(random.nextBetween(-10000, 10000) * 0.0000375, 0.75,
                random.nextBetween(-10000, 10000) * 0.0000375);
        throwItem(origin, velocity, Style.ULTIMATE_SCATTER);
        full(ParticleTypes.CRIT, origin, 2, 0.2, 0);
        sound(SoundEvents.ENTITY_SNOWBALL_THROW, at, 2, 1);
    }

    @Override public void throwAimed(LivingEntity boss, ServerPlayerEntity target) {
        var feet = boss.getPos();
        var origin = feet.add(0, 1.5, 0);
        if (target != null) {
            // The R20 launch solve starts at the caster's feet and aims at the target's torso.
            var velocity = ItemBallistics.velocity(feet, target.getPos().add(0, 1, 0), 25);
            throwItem(origin, velocity, Style.ULTIMATE_AIMED);
        }
        full(ParticleTypes.CRIT, origin, 30, 0.2, 0);
        sound(SoundEvents.ENTITY_SNOWBALL_THROW, feet, 2, 1);
    }

    private void throwItem(Vec3d origin, Vec3d velocity, Style style) {
        throwItem(origin, velocity, style, null);
    }

    private void throwItem(Vec3d origin, Vec3d velocity, Style style, RemainsBombEffects.Variant variant) {
        ItemStack stack = variant == null ? new ItemStack(Items.TNT) : NetherAppearance.bomberHead();
        var display = new ItemEntity(world, origin.x, origin.y, origin.z, stack, velocity.x, velocity.y, velocity.z);
        display.setPickupDelayInfinite();
        display.setGlowing(true);
        display.setInvulnerable(true);
        UltimateChaos.outline(world, display, variant == null ? Formatting.RED : variant.outline);
        add(display);
        flying.add(new Flight(display, style, world.getTime(), variant));
    }

    void tick(List<ServerPlayerEntity> active) {
        flying.removeIf(flight -> !step(flight));
        planted.removeIf(charge -> !step(charge, active));
    }

    private boolean step(Flight flight) {
        var display = flight.display;
        if (display.isRemoved()) {
            remove(display);
            return false;
        }
        if (flight.born == world.getTime()) return true;
        ++flight.age;
        var at = display.getPos();
        if (flight.variant == null) {
            full(ParticleTypes.LARGE_SMOKE, at, 1, 0, 0);
            full(ParticleTypes.ELECTRIC_SPARK, at, 2, 0, 0.5);
            full(ParticleTypes.SMOKE, at, 2, 0, 0.1);
        } else remains.trail(at, flight.variant);
        if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at).down()))) {
            if (flight.variant == null) {
                PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1,
                        flight.style == Style.ULTIMATE_AIMED ? 1 : -1, 0);
                sound(SoundEvents.ENTITY_TNT_PRIMED, at, 2, 1);
                sound(SoundEvents.ENTITY_PLAYER_BIG_FALL, at, 2, 1);
            } else remains.land(at, flight.variant);
            plant(flight, at);
            remove(display);
            return false;
        }
        if (flight.age < 100) return true;
        remove(display);
        return false;
    }

    private void plant(Flight flight, Vec3d at) {
        var hitbox = EntityType.SLIME.create(world, SpawnReason.COMMAND);
        if (hitbox == null) return;
        hitbox.setSize(1, false);
        hitbox.setPosition(at.add(0, flight.variant == null ? -0.5 : -1, 0));
        hitbox.setAiDisabled(true);
        hitbox.setNoGravity(true);
        hitbox.setSilent(true);
        ActorVisibility.hide(hitbox);
        hitbox.setInvulnerable(true);
        var display = NameMarker.create(world, at.add(0, flight.variant == null ? -1.15 : -1.65, 0), TAG, null);
        display.equipStack(EquipmentSlot.HEAD, flight.variant == null ? new ItemStack(Items.TNT) : NetherAppearance.bomberHead());
        display.setGlowing(true);
        add(hitbox);
        add(display);
        if (flight.variant != null) {
            ActorVisibility.setCombatName(hitbox, Text.translatable("zb.zombie.name.nethertnt").formatted(Formatting.DARK_RED));
            UltimateChaos.outline(world, display, flight.variant.outline);
        } else if (!flight.style.chaos()) ActorVisibility.setCombatName(hitbox, Text.translatable("zb.item.tnt.name").formatted(Formatting.RED));
        hitbox.addCommandTag("zb.pl.debug_clear_mob");
        var charge = new Charge(hitbox, display, flight.style, world.getTime(), flight.variant);
        planted.add(charge);
        guns.track(hitbox, (shooter, strike, hit) -> disarmByHit(charge, shooter, strike, hit), 1000);
    }

    private boolean step(Charge charge, List<ServerPlayerEntity> active) {
        if (charge.disarmed) return false;
        if (charge.hull.isRemoved() || charge.display.isRemoved()) {
            disposeCharge(charge);
            return false;
        }
        if (charge.born == world.getTime()) return true;
        if (charge.style.chaos()) return stepUltimate(charge, active);
        if (charge.variant != null) return stepRemains(charge, active);
        boolean burst = charge.style == Style.BURST;
        int radius = burst ? 8 : 3;
        int fuse = burst ? 100 : 20;
        int age = ++charge.age;
        charge.display.setYaw(age * 10);
        updateStandardColor(charge, burst, age);
        var at = charge.hull.getPos();
        charge.dustYaw += 9;
        charge.hull.setYaw(charge.dustYaw);
        warnStandard(at, charge.dustYaw, radius, burst, false);
        if (burst) warnStandard(at, charge.dustYaw, radius, true, true);
        if (age < fuse) return true;
        disposeCharge(charge);
        explode(at, active, radius, burst);
        return false;
    }

    private boolean stepRemains(Charge charge, List<ServerPlayerEntity> active) {
        int age = ++charge.age;
        var at = charge.hull.getPos();
        charge.display.setYaw(age * 10);
        charge.dustYaw += 9;
        charge.hull.setYaw(charge.dustYaw);
        remains.warn(at, charge.dustYaw, age, charge.variant, charge.display);
        if (age < 30) return true;
        remains.burst(at, charge.variant, active);
        disposeCharge(charge);
        return false;
    }

    private void updateStandardColor(Charge charge, boolean burst, int age) {
        if (!(burst ? BURST_FLASH : THROW_FLASH).contains(age)) return;
        boolean white = burst ? age == 22 || age == 45 || age == 64 || age == 79 || age == 90 || age == 97
                : age == 5 || age == 14 || age == 19;
        UltimateChaos.outline(world, charge.display, white ? Formatting.WHITE : Formatting.RED);
    }

    private void warnStandard(Vec3d at, float yaw, int radius, boolean burst, boolean unfiltered) {
        var heading = FunctionLaserEffects.forward(yaw, 0).multiply(radius);
        warnPoint(at.add(heading), unfiltered);
        warnPoint(at.subtract(heading), !burst || unfiltered);
        if (!burst) return;
        var left = FunctionLaserEffects.localOffset(yaw, 0, radius, 0, 0);
        warnPoint(at.add(left), unfiltered);
        warnPoint(at.subtract(left), unfiltered);
    }

    private void warnPoint(Vec3d at, boolean unfiltered) {
        if (unfiltered) PlParticles.mapCue(world, WARNING, at, 1, 0, 0, 0, 0);
        else PlParticles.otherLevels(world, WARNING, at, 1, 1, 0);
    }

    private void explode(Vec3d at, List<ServerPlayerEntity> players, int radius, boolean burst) {
        if (burst) {
            full(ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 20, 0, 0.2);
            full(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        } else full(ParticleTypes.EXPLOSION, at, 3, 0, 0);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, burst ? 1 : -1, 0);
        full(ParticleTypes.LAVA, at, 5, 0, 0);
        full(ParticleTypes.LARGE_SMOKE, at, 5, 0, 0.3);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 1);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 2, 0);
        if (burst) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 1);
        for (var player : players) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > radius * radius) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
            bomberDamage.accept(player, burst ? 80 : 40);
            hint(player);
        }
    }

    private boolean stepUltimate(Charge charge, List<ServerPlayerEntity> players) {
        int age = ++charge.age;
        var at = charge.hull.getPos();
        boolean aimed = charge.style == Style.ULTIMATE_AIMED;
        int radius = aimed ? 7 : 3;
        charge.display.setYaw(MathHelper.wrapDegrees(age * 10));
        switch (age) {
            case 2, 15, 24, 29 -> UltimateChaos.outline(world, charge.display, Formatting.WHITE);
            case 9, 20, 27, 30 -> UltimateChaos.outline(world, charge.display, Formatting.RED);
            default -> { }
        }
        warnUltimateCharge(at, charge.dustYaw += 9, radius, aimed);
        if (age < 30) return true;
        disposeCharge(charge);
        if (aimed) {
            full(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, -1, 1, 0);
        } else {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
        }
        full(ParticleTypes.FLASH, at, 1, 0, 0);
        full(ParticleTypes.LAVA, at, 5, 0, 0);
        full(ParticleTypes.LARGE_SMOKE, at, 5, 0, 0.3);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 1);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 2, 0);
        for (var player : players) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > radius * radius) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 3, false, true, true));
            ultimateDamage.accept(player, aimed ? 60 : 120);
            hint(player);
        }
        return false;
    }

    private void warnUltimateCharge(Vec3d at, float yaw, int radius, boolean aimed) {
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var ahead = forward.multiply(radius);
        var across = forward.crossProduct(FunctionLaserEffects.forward(yaw, -90)).negate().multiply(radius);
        var points = aimed ? List.of(at.add(ahead), at.subtract(ahead), at.add(across), at.subtract(across))
                : List.of(at.add(ahead), at.subtract(ahead));
        for (var point : points) PlParticles.otherLevels(world, WARNING, point, 1, 1, 0);
        // The second authored pass uses the same yaw and reaches the closed-particle setting as well.
        for (var point : points) PlParticles.mapCue(world, WARNING, point, 1, 0, 0, 0, 0);
    }

    private void hint(ServerPlayerEntity player) {
        if (!hasSeenHint.add(player.getUuid())) return;
        player.sendMessage(Text.translatable("zb.zombie.tnt.tellraw"), false);
        for (int index = 0; index < 2; index++) {
            ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
    }

    private void disarm(Charge charge) {
        charge.disarmed = true;
        var at = charge.hull.getPos();
        if (charge.variant != null) remains.disarm(at, charge.variant);
        else {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1,
                    charge.style == Style.ULTIMATE_AIMED ? 1 : -1, 0);
            sound(SoundEvents.BLOCK_GRASS_BREAK, at, 1, 2);
        }
        disposeCharge(charge);
    }

    private void disposeCharge(Charge charge) {
        guns.untrack(charge.hull);
        remove(charge.hull);
        remove(charge.display);
    }

    private void disarmByHit(Charge charge, ServerPlayerEntity player, CombatStrike strike, EntityHitResult contact) {
        if (charge.disarmed) return;
        boolean critical = strike.isGun() && GunModule.criticalHit(contact);
        if (strike.isGun()) guns.recordCombatHit(player, critical);
        if (charge.style == Style.ULTIMATE_SCATTER) {
            var gold = powerups.gold(critical ? strike.criticalGold() : strike.hitGold());
            CombatFeedback.reward(economy, player, gold, critical, strike);
        }
        disarm(charge);
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        for (var charge : planted) {
            if (charge.hull != target || charge.disarmed) continue;
            if (charge.style == Style.ULTIMATE_SCATTER) {
                CombatFeedback.reward(economy, player, powerups.gold(10), false, null);
            }
            disarm(charge);
            return true;
        }
        return false;
    }

    int observerWeapons() {
        return (int) planted.stream().filter(charge -> !charge.disarmed && charge.hull.isAlive()).count();
    }

    void clearRemains() {
        flying.removeIf(flight -> {
            if (flight.variant == null) return false;
            remove(flight.display);
            return true;
        });
        planted.removeIf(charge -> {
            if (charge.variant == null) return false;
            disposeCharge(charge);
            return true;
        });
    }

    void clearPlanted() {
        planted.forEach(this::disposeCharge);
        planted.clear();
    }

    void clear() {
        clearPlanted();
        List.copyOf(parts).forEach(this::remove);
        parts.clear();
        flying.clear();
        hasSeenHint.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private void remove(Entity entity) {
        parts.remove(entity);
        UltimateChaos.clearOutline(world, entity);
        entity.discard();
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private static final class Flight {
        final ItemEntity display;
        final Style style;
        final RemainsBombEffects.Variant variant;
        final long born;
        int age;

        Flight(ItemEntity display, Style style, long born, RemainsBombEffects.Variant variant) {
            this.display = display;
            this.style = style;
            this.variant = variant;
            this.born = born;
        }
    }

    private static final class Charge {
        final SlimeEntity hull;
        final ArmorStandEntity display;
        final Style style;
        final RemainsBombEffects.Variant variant;
        final long born;
        int age;
        float dustYaw;
        boolean disarmed;

        Charge(SlimeEntity hull, ArmorStandEntity display, Style style, long born, RemainsBombEffects.Variant variant) {
            this.hull = hull;
            this.display = display;
            this.style = style;
            this.variant = variant;
            this.born = born;
        }
    }
}
