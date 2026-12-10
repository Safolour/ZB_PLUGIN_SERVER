package zb.pl.map.firelord;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;
import java.util.Optional;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.mob.CombatMobs;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import zb.pl.map.firelord.escape.FirelordEscape;
import zb.pl.economy.MatchEconomy;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.presentation.CombatFeedback;
import zb.pl.element.ElementalReactions;
import zb.pl.map.ArenaTerrain;
import zb.pl.map.CoreDoor;
import zb.pl.map.temperature.HeatModel;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.settings.PlParticles;
import zb.pl.shop.WallShops;
import zb.pl.presentation.FloatingHealth;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** Owns the R40 fighter and the transitions between the arena, shield and escape. */
public final class FirelordEncounter {
    public static final String SPAWN = "nether/firelord/spawn_north";
    private static final String NAME = "zb.zombie.name.firelord";
    private static final String SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTVjMjNiNzliZWRjNWNhOTJkODQ4Nzg0OTVkNjlkZmM2YjQ3MjI0YjUxYzU3ZjFjYWVhNTVlN2MyYTg1MzcifX19";
    private final ServerWorld world;
    private final FirelordArena arena;
    private final FirelordMusic music;
    private final FirelordVisuals visuals;
    private final FirelordTravel travel;
    private final FirelordProjectiles projectiles;
    private final FirelordBeams beams;
    private final FirelordCircles circles;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final HeatModel heat;
    private final CoreDoor door;
    private final FirelordShelter shelter;
    private final FirelordShield shield;
    private final FirelordNeutralization neutralization;
    private final FirelordEclipse eclipse;
    private final FirelordSunflare sunflare;
    private final FirelordLegion legion;
    private final FirelordEscape escape;
    private final CombatMobs mobs;
    private final WallShops shops;
    private final IntSupplier partySize;
    private final Predicate<ServerPlayerEntity> activeParticipant;
    private final Map<UUID, Integer> kills = new HashMap<>();
    private FirelordVitals vital;
    private final ElementalReactions elements;
    private ZombieEntity body;
    private FloatingHealth bar;
    private CombatArmor armor;
    private FirelordAssault assault;
    private boolean introQueued, returning;
    private int retry, eclipseRepeat = -1;

    public FirelordEncounter(ServerWorld world, ArenaTerrain terrain, CoreDoor door, HeatModel heat, GunModule guns,
                             MatchEconomy economy, PowerupModule powerups, CombatMobs mobs, WallShops shops,
                             SkillDamage.Sink immediateSkillDamage, BiConsumer<ServerPlayerEntity, Text> downCorePlayer,
                             SkillDamage.Sink queuedSkillDamage,
                             IntSupplier partySize, Predicate<ServerPlayerEntity> participant, Predicate<ServerPlayerEntity> activeParticipant,
                             BiConsumer<ServerPlayerEntity, Vec3d> returnParticipant, ElementalReactions elements) {
        this.world = world;
        this.elements = elements;
        this.door = door;
        this.heat = heat;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.partySize = partySize;
        this.activeParticipant = activeParticipant;
        this.mobs = mobs;
        this.shops = shops;
        arena = new FirelordArena(world, terrain);
        music = new FirelordMusic(world);
        visuals = new FirelordVisuals(world);
        travel = new FirelordTravel(world, visuals);
        shelter = new FirelordShelter(world, visuals);
        shield = new FirelordShield(world, visuals);
        projectiles = new FirelordProjectiles(world, visuals, immediateSkillDamage, shelter);
        beams = new FirelordBeams(world, visuals, shelter, guns, () -> body, immediateSkillDamage);
        neutralization = new FirelordNeutralization(world, visuals, mobs, shelter, immediateSkillDamage, queuedSkillDamage, heat, guns, economy,
                powerups, id -> kills.merge(id, 1, Integer::sum));
        eclipse = new FirelordEclipse(world, arena, visuals, projectiles, shelter, immediateSkillDamage);
        sunflare = new FirelordSunflare(world, visuals, immediateSkillDamage);
        legion = new FirelordLegion(world, visuals, shelter, mobs, guns, economy, powerups, heat, immediateSkillDamage,
                neutralization.bomb(), id -> kills.merge(id, 1, Integer::sum), neutralization::clearApostleCastDisplays);
        escape = new FirelordEscape(world, terrain, door, heat, downCorePlayer, queuedSkillDamage, visuals, guns, economy, powerups,
                this::clearArenaCombat, participant, activeParticipant, returnParticipant);
        neutralization.ghast().chaseHit(escape::hitPursuer);
        circles = new FirelordCircles(world, visuals, powerups, queuedSkillDamage, heat::raise);
    }

    public void start() {
        if (vital != null) return;
        vital = new FirelordVitals();
        arena.openingFloor();
        music.start();
    }

    public void summon() {
        introQueued = true;
        retry = 0;
    }

    public void tick(List<ServerPlayerEntity> active) {
        if (vital == null || finished() || failed()) return;
        music.tick();
        projectiles.tick(active);
        beams.tick(active);
        var phase = vital.phase();
        if (phase == FirelordVitals.Phase.ESCAPE) neutralization.stopAttacks();
        neutralization.tick(active, phase == FirelordVitals.Phase.ECLIPSE && !eclipse.waiting(),
                !escape.chaseOwns(neutralization.ghast().body()));
        eclipse.tickEffects(active);
        travel.tick(body);
        if (body != null && body.isAlive()) {
            elements.tickMob(body);
            if (!travel.moving() && beginShieldIfReady(phase)) return;
        }
        if (phase == FirelordVitals.Phase.ECLIPSE) eclipse.tickMeteorClocks(active);
        if (travel.moving()) {
            if (body != null && (phase == FirelordVitals.Phase.ASSAULT || phase == FirelordVitals.Phase.ECLIPSE && !eclipse.flying())) {
                circles.advanceClock();
                if (phase == FirelordVitals.Phase.ECLIPSE) {
                    sunflare.tick(body, active, true, assault::reset);
                    if (eclipseRepeat >= 0) ++eclipseRepeat;
                }
            }
            if (travel.arrived()) arrive(active);
            return;
        }
        if (body == null) {
            if (introQueued && (retry == 0 || --retry == 0)) startIntro(active);
            return;
        }
        if (body.isRemoved() || !body.isAlive()) {
            guns.untrack(body);
            elements.remove(body);
            visuals.remove(body);
            visuals.remove(bar.entity());
            body = null;
            bar = null;
            assault.reset();
            assault = null;
            circles.clear();
            introQueued = true;
            retry = 20;
            return;
        }
        bar.tick(vital.health());
        switch (vital.phase()) {
            case ASSAULT -> tickAssault(active, false);
            case ECLIPSE -> tickAssault(active, true);
            case NEUTRALIZATION -> {
                shield.tick(body);
                if (neutralization.done()) firstBombLanded();
            }
            case LEGION -> {
                shield.tick(body);
                legion.tick(active);
                if (legion.done()) secondBombLanded();
            }
            case ESCAPE -> {
                legion.tick(active);
                escape.tick(active, neutralization.ghast().body(), body);
                if (escape.complete()) finishEscape();
            }
            default -> { }
        }
    }

    public boolean sheltersNativeDamage(ServerPlayerEntity player) {
        var at = player.getPos();
        return shelter.protects(at) && (body == null || !body.isAlive() || body.squaredDistanceTo(at) > 16);
    }

    public boolean shelterHit(Vec3d at, int tenths) { return shelter.intercept(at, tenths); }

    public int alive() {
        return (vital == null || finished() || body == null && !introQueued ? 0 : 1) + neutralization.alive() + legion.alive();
    }
    public int kills(UUID player) { return kills.getOrDefault(player, 0); }
    public boolean finished() { return vital != null && vital.phase() == FirelordVitals.Phase.DEFEATED; }
    public boolean failed() { return escape.failed(); }
    public boolean escapePhase() { return vital != null && vital.phase() == FirelordVitals.Phase.ESCAPE; }
    public void stopMusic() { music.stop(); }
    public void debugClear() {
        debugClearNeutralizationGhast();
        if (vital == null || finished()) return;
        vital.debugDefeat();
        clearArenaCombat();
        clearEncounterEffects();
        introQueued = false;
        returning = false;
        retry = 0;
        eclipseRepeat = -1;
    }

    public void debugClearNeutralizationGhast() { neutralization.ghast().clear(); }
    public boolean use(ServerPlayerEntity player, Entity target, boolean plainInteraction) {
        // Interaction entities get an interact-at packet before the ordinary right-click.
        return plainInteraction ? escape.use(player, target) : escape.ownsInteraction(target);
    }
    public boolean useBlock(ServerPlayerEntity player, BlockPos position) { return escape.useBlock(player, position); }
    public boolean terminalClick(ServerPlayerEntity player, String token, int cell) { return escape.click(player, token, cell); }
    public void join(ServerPlayerEntity player) { music.join(player); }
    public void leave(ServerPlayerEntity player) { escape.leave(player); }
    public void onLoad(Entity entity) { visuals.onLoad(entity); escape.onLoad(entity); }
    public void purified() { eclipse.purify(world.getPlayers(activeParticipant)); }

    public boolean slash(ServerPlayerEntity player, Entity target) {
        if (body == null || body != target) return neutralization.slash(player, target) || legion.slash(player, target) || escape.slash(player, target);
        hit(player, null, null);
        return true;
    }

    public void restoreEscapeTerrain() { escape.restoreTerrain(); }

    public void initializePostEncounterDoor() { door.restoreLocked(); }

    public void leaveRound() {
        // Return participants in the escape area before restoring its doors/floors.
        escape.returnForRoundChange();
        resetEncounter();
        restoreEscapeTerrain();
        door.restoreLocked();
    }

    public void stop() {
        resetEncounter();
        kills.clear();
    }

    private void resetEncounter() {
        if (body != null) {
            guns.untrack(body);
            elements.remove(body);
        }
        if (assault != null) assault.reset();
        music.stop();
        projectiles.clear();
        beams.clear();
        travel.clear();
        circles.clear();
        escape.clear();
        shops.stopCore();
        legion.clear();
        neutralization.clear();
        eclipse.clear();
        sunflare.clear();
        shelter.clear();
        shield.clear();
        visuals.clear();
        if (vital != null && !finished()) door.restoreLocked();
        vital = null;
        body = null;
        bar = null;
        assault = null;
        introQueued = false;
        returning = false;
        retry = 0;
        eclipseRepeat = -1;
    }

    static Text ability(String key) {
        return Text.translatable("zb.zombie.name.using", Text.translatable(NAME), Text.translatable(NAME + "." + key));
    }

    private void startIntro(List<ServerPlayerEntity> active) {
        var landing = arena.eclipseLanding(FirelordArena.EclipseStation.PORTAL, active);
        if (landing == null) {
            retry = 20;
            return;
        }
        for (var player : world.getPlayers()) if (FirelordArena.inArena(player)) {
            player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 2, 1);
            player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.HOSTILE, 2, 1);
        }
        travel.start(FirelordArena.PORTAL, landing, FirelordTravel.Kind.INTRO, Vec3d.ZERO);
        visuals.chat(Text.translatable("zb.zombie.spawn", Text.translatable(NAME)).formatted(Formatting.RED));
    }

    private void depart(Vec3d landing) {
        var kind = returning ? FirelordTravel.Kind.SHIELD_RETURN : FirelordTravel.Kind.NORMAL;
        var heading = FirelordProjectiles.direction(body.getYaw(), body.getPitch());
        travel.start(body.getPos().add(0, 1, 0), landing, kind, heading);
        body.setAiDisabled(true);
        body.setInvulnerable(true);
        body.setNoGravity(true);
        body.setVelocity(Vec3d.ZERO);
        body.setPosition(body.getPos().add(0, 10_000, 0));
        bar.tick(vital.health());
    }

    private void arrive(List<ServerPlayerEntity> active) {
        boolean intro = body == null;
        boolean valid = !intro || travelDestinationClear();
        var at = travel.finish(valid);
        if (!valid) {
            startIntro(active);
            return;
        }
        if (intro) {
            spawn(at);
            return;
        }
        if (returning) {
            returning = false;
            body.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
            body.setHeadYaw(0);
            body.setBodyYaw(0);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, at.add(0, 1, 0), 100, 50, 0.3);
            visuals.sound(SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR, SoundCategory.RECORDS, at, 10, 2);
            visuals.chat(Text.translatable("zb.zombie.firelord.4"));
            if (vital.phase() == FirelordVitals.Phase.NEUTRALIZATION) neutralization.begin();
            else if (vital.phase() == FirelordVitals.Phase.LEGION) legion.start();
        } else {
            body.setPosition(at);
            body.fallDistance = 0;
            body.setNoGravity(false);
            body.setAiDisabled(false);
            body.setInvulnerable(false);
            if (eclipse.flying()) eclipse.land(body);
            else assault.landed();
        }
        bar.tick(vital.health());
    }

    private boolean travelDestinationClear() { return arena.freeForArrival(travel.destination()); }

    private void spawn(Vec3d at) {
        introQueued = false;
        body = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        body.setPosition(at);
        body.setPersistent();
        body.setCanPickUpLoot(false);
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        body.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(27);
        MobHealthView.sync(body, vital.health(), FirelordVitals.MAX_HEALTH);
        ActorVisibility.setCombatName(body, Text.translatable(NAME).formatted(Formatting.GOLD));
        var head = new ItemStack(Items.PLAYER_HEAD);
        var profile = new PropertyMap();
        profile.put("textures", new Property("textures", SKIN));
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), profile));
        body.equipStack(EquipmentSlot.HEAD, head);
        body.equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE));
        body.equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS));
        body.equipStack(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS));
        var sword = new ItemStack(Items.GOLDEN_SWORD);
        sword.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        sword.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        body.equipStack(EquipmentSlot.MAINHAND, sword);
        for (var slot : EquipmentSlot.values()) body.setEquipmentDropChance(slot, 0);
        body.addCommandTag("zb.pl.firelord_body");
        body.addCommandTag("zb.pl.debug_clear_mob");
        GravityVortices.anchor(body, true);
        visuals.add(body);
        bar = new FloatingHealth(world, body, 15, FirelordVitals.MAX_HEALTH, 2.3, 5, 5, FirelordVisuals.TAG, visuals::add);
        bar.tick(vital.health());
        elements.attach(body, null, false, amount -> {
            if (vital.damage(amount)) {
                MobHealthView.sync(body, vital.health(), FirelordVitals.MAX_HEALTH);
                bar.damage();
            }
            else if (shieldedOnPlatform()) shield.blocked(body);
        });
        armor = new CombatArmor(80);
        assault = new FirelordAssault(world, arena, visuals, projectiles, beams, body, heat::raise);
        guns.trackBoss(body, this::hit,
                FirelordVitals.MAX_HEALTH, armor, false, vital::health, GunModule.TargetShape.STANDARD);
        guns.gunResistance(body, 100);
    }

    private void hit(ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
        if (travel.moving() || body == null || !body.isAlive()) return;
        if (escapePhase()) {
            escape.hitPursuer();
            return;
        }
        if (shieldedOnPlatform()) {
            shield.blocked(body);
            return;
        }
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        int damage = gun == null ? armor.reduce(60) : gun.healthDamage(armor, heat.gunPercent(), critical, 100);
        if (!vital.damage(damage)) return;
        MobHealthView.sync(body, vital.health(), FirelordVitals.MAX_HEALTH);
        bar.damage();
        CombatFeedback.hurt(world, body, player, gun);
        if (gun != null) {
            if (gun.isGun()) guns.recordCombatHit(player, critical);
            if (gun.usesRangedContactEffects()) elements.shot(player, body);
        }
        if (!elements.noGold(body)) CombatFeedback.reward(economy, player, powerups.gold(gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
    }

    private boolean shieldedOnPlatform() {
        return !returning && (vital.phase() == FirelordVitals.Phase.NEUTRALIZATION || vital.phase() == FirelordVitals.Phase.LEGION);
    }

    private void tickAssault(List<ServerPlayerEntity> active, boolean second) {
        boolean flaring = second && sunflare.tick(body, active, false, assault::reset);
        boolean circleWasActive = circles.active();
        boolean circleStarted = (!second || !eclipse.busy())
                && circles.tick(body, !second || !flaring && eclipseRepeat < 0, active);
        if (second) {
            if (circleStarted) eclipse.queueMeteors();
            if ((circleStarted || circleWasActive) && !circles.active()) eclipseRepeat = 0;
            else if (eclipseRepeat >= 0) ++eclipseRepeat;
        }
        if (second && eclipse.busy()) {
            var event = eclipse.tickFighter(body, active, this::depart);
            if (event != FirelordEclipse.FighterEvent.NONE) {
                assault.reset();
                circles.clear();
                if (event == FirelordEclipse.FighterEvent.FIRST_LAUNCH) sunflare.queue();
            }
            return;
        }
        if (flaring) return;
        if (second && eclipseRepeat >= 1200 && !assault.busy()
                && eclipse.repeat(body, active, this::depart)) {
            eclipseRepeat = -1;
            circles.clear();
            return;
        }
        var landing = assault.tick(active, second, circles.active());
        if (landing != null) depart(landing);
    }

    private boolean beginShieldIfReady(FirelordVitals.Phase phase) {
        if (phase != FirelordVitals.Phase.ASSAULT && phase != FirelordVitals.Phase.ECLIPSE) return false;
        boolean second = phase == FirelordVitals.Phase.ECLIPSE;
        // Check the fighter's existing actions before starting any new attacks or meteor volleys.
        if (!vital.beginShield(assault.busy() || circles.active() || second && (eclipse.busy() || sunflare.busy()))) return false;
        if (second) eclipse.stopQueuingMeteors();
        startReturn();
        return true;
    }

    private void startReturn() {
        returning = true;
        assault.reset();
        circles.clear();
        armor.setPoints(100);
        body.addCommandTag("skill.firelord.shield");
        var at = body.getPos();
        depart(FirelordArena.PLATFORM);
        visuals.sound(SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, at, 1.5f, 0.5f);
        visuals.sound(SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, at, 1.5f, 0.7f);
    }

    private void firstBombLanded() {
        arena.neutralizedFloor();
        door.firstBomb();
        visuals.chat(Text.translatable("zb.zombie.firelord.8"));
        releaseShield();
        body.setNoGravity(false);
        body.setInvulnerable(false);
        assault.reset();
        eclipse.start(body);
    }

    private void secondBombLanded() {
        shelter.clear();
        arena.escapeFloor();
        door.secondBomb();
        visuals.chat(Text.translatable("zb.zombie.firelord.8.0"));
        visuals.chat(Text.translatable("zb.zombie.firelord.6.0"));
        for (var player : world.getPlayers()) player.playSoundToPlayer(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 1.5f, 2);
        releaseShield();
        body.setAiDisabled(true);
        body.setInvulnerable(true);
        heat.chase(true);
        music.escape();
        escape.start(partySize.getAsInt());
        shops.startCore();
    }

    private void releaseShield() {
        vital.disarmShield();
        armor.setPoints(80);
        body.removeCommandTag("skill.firelord.shield");
        PlParticles.otherLevels(world, ParticleTypes.FLAME, body.getPos().add(0, 1, 0), 30, 15, 0.4, 0.7, 0.4, 0.1);
    }

    private void clearArenaCombat() {
        mobs.clearNetherEncounterMobs();
        legion.clear();
        neutralization.clearElites();
        eclipse.clear();
        sunflare.clear();
        projectiles.clear();
        beams.clear();
    }

    private void finishEscape() {
        clearEncounterEffects();
        vital.escapeEnded();
    }

    private void clearEncounterEffects() {
        if (body != null) {
            guns.untrack(body);
            elements.remove(body);
            body.stopRiding();
            visuals.remove(body);
            if (bar != null) visuals.remove(bar.entity());
        }
        body = null;
        bar = null;
        assault = null;
        neutralization.clear();
        shelter.clear();
        travel.clear();
        escape.clear();
        shops.stopCore();
        door.restoreLocked();
        arena.finishedFloor();
        music.stop();
    }

    private static ItemStack dyed(Item item) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(16_755_200));
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        return stack;
    }
}
