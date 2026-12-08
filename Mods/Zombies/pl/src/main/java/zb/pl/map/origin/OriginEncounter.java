package zb.pl.map.origin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.ToIntFunction;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.map.ArenaTerrain;
import zb.pl.mob.CreationGear;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** Owns R70 phase changes and combat routing. Individual attacks and presentations own their timers. */
public final class OriginEncounter {
    public static final String SPAWN = "creation/origin/0";
    static final Vec3d CENTER = new Vec3d(300.5, 92.0625, 150.5);
    static final Vec3d P2_CENTER = new Vec3d(348.5, 92, 150.5);
    static final Vec3d PARKING = new Vec3d(300.5, 73, 150.5);
    private static final Vec3d TITAN_ENTRY = new Vec3d(352.5, 92, 135.5);
    private static final Vec3d ECLIPSE_PLATFORM = new Vec3d(348.5, 92, 135.5);
    private static final int FIRST_LIGHTNING = OriginFighter.ORIGIN_HEALTH * 3 / 4;
    private static final int TRANSITION_HEALTH = OriginFighter.ORIGIN_HEALTH / 2;
    private static final int LAST_LIGHTNING = OriginFighter.ORIGIN_HEALTH / 4;
    private static final int ECLIPSE_HEALTH = OriginFighter.TITAN_HEALTH / 2;
    private static final int ECLIPSE_WARNING = 8, ECLIPSE_LAUNCH = ECLIPSE_WARNING + 40;
    private static final int ECLIPSE_RECOVER = ECLIPSE_LAUNCH + 20;

    private enum Phase { IDLE, PRELUDE, ORIGIN, TO_TITAN, TITAN, TO_ORIGIN, FINAL_ORIGIN, WON, FAILED }

    private final ServerWorld world;
    private final ArenaTerrain terrain;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final IntSupplier gunPercent;
    private final OriginEffects effects;
    private final BiConsumer<ServerPlayerEntity, Integer> shift;
    private final IntConsumer moveShops;
    private final OriginMusic music;
    private final OriginTransition transition;
    private final OriginLanding landing;
    private final OriginDeathRays deathRays;
    private final OriginCombat originCombat;
    private final TitanCombat titanCombat;
    private final TitanEclipse eclipse;
    private final CreationGear equipment;
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Map<UUID, Boolean> eastSide = new HashMap<>();
    private OriginFighter origin, titan;
    private Phase phase = Phase.IDLE;
    private int eclipseAge = -1;
    private long originSpawnTick;
    private boolean titanArena, usedFirstLightning, usedLastLightning, usedEclipse;

    public OriginEncounter(ServerWorld world, ArenaTerrain terrain, GunModule guns, MatchEconomy economy,
                           PowerupModule powerups, IntSupplier gunPercent, SkillDamage.Sink queuedDamage,
                           SkillDamage.Sink lightningDamage, SkillDamage.Sink titanStormDamage, SkillDamage.Sink forcedDown,
                           ToIntFunction<Vec3d> livingMembers,
                           BiConsumer<ServerPlayerEntity, Text> eliminate,
                           BiConsumer<ServerPlayerEntity, Integer> shift, IntConsumer moveShops) {
        this.world = world;
        this.terrain = terrain;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.gunPercent = gunPercent;
        this.shift = shift;
        this.moveShops = moveShops;
        effects = new OriginEffects(world);
        music = new OriginMusic(world);
        transition = new OriginTransition(world, effects);
        landing = new OriginLanding(world);
        deathRays = new OriginDeathRays(world, effects);
        originCombat = new OriginCombat(world, effects, queuedDamage, lightningDamage, forcedDown, guns, economy, powerups, livingMembers);
        titanCombat = new TitanCombat(world, effects, queuedDamage, titanStormDamage);
        eclipse = new TitanEclipse(world, effects, guns, economy, powerups, this::recordKill, this::fail, deathRays::eclipse, eliminate);
        equipment = new CreationGear(world);
    }

    public void start() {
        if (phase != Phase.IDLE) return;
        phase = Phase.PRELUDE;
        terrain.authoredFloor(277);
        music.start(1);
    }

    public void summon() {
        if (phase != Phase.PRELUDE) return;
        origin = new OriginFighter(world, effects, equipment, false);
        phase = Phase.ORIGIN;
        originSpawnTick = world.getTime();
        originCombat.start(origin, false);
        effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2, 1);
        effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 2, 1);
        effects.light(new Vec3d(300.5, 110, 120.5), 1, true);
        effects.audience().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", origin.name).formatted(Formatting.RED), false));
    }

    public void tick(List<ServerPlayerEntity> active) {
        if (phase == Phase.IDLE || phase == Phase.FAILED) return;
        music.tick();
        if (phase == Phase.ORIGIN || phase == Phase.TO_TITAN || phase == Phase.FINAL_ORIGIN) {
            landing.sample(origin.body.getPos(), active);
        }
        effects.tick();
        transition.tick(active);
        titanCombat.tickStorm(active);
        deathRays.tick();
        if (origin != null) origin.tick();
        if (titan != null) titan.tick();
        switch (phase) {
            case ORIGIN, FINAL_ORIGIN -> tickOrigin(active);
            case TO_TITAN -> tickDeparture();
            case TITAN -> tickTitan(active);
            case TO_ORIGIN -> tickReturn(active);
            default -> { }
        }
        eclipse.tick();
    }

    public int alive() {
        int boss = switch (phase) {
            case ORIGIN, TO_TITAN, TITAN, TO_ORIGIN, FINAL_ORIGIN -> 1;
            default -> 0;
        };
        return boss + (eclipse.active() ? 1 : 0) + originCombat.robotsAlive();
    }

    public boolean finished() { return phase == Phase.WON && !eclipse.active(); }
    public boolean failed() { return phase == Phase.FAILED; }
    public int kills(UUID player) { return kills.getOrDefault(player, 0) + originCombat.robotKills(player); }
    public void onLoad(Entity entity) { effects.onLoad(entity); }
    public void tickAfterMatch() {
        deathRays.tick();
        effects.tick();
    }

    public void join(ServerPlayerEntity player) {
        music.join(player);
        Boolean wasEast = eastSide.put(player.getUuid(), titanArena);
        // An offline participant can miss the lateral movement during a phase change.
        boolean startsEast = wasEast != null ? wasEast : player.getX() >= 333 && player.getX() <= 364;
        if (startsEast != titanArena) shift.accept(player, titanArena ? 48 : -48);
    }

    public boolean slash(ServerPlayerEntity player, Entity target) {
        if (originCombat.slash(player, target) || eclipse.slash(player, target)) return true;
        OriginFighter fighter = origin != null && target == origin.body ? origin : titan != null && target == titan.body ? titan : null;
        if (fighter == null) return false;
        hit(fighter, player, null, null);
        return true;
    }

    public void matchEnded() {
        music.stop();
        originCombat.stop();
        titanCombat.clear();
        transition.clear();
        effects.clearDebris();
        eclipse.clear();
        remove(origin);
        remove(titan);
        origin = titan = null;
    }

    public void leaveRound() {
        if (titanArena) moveAudience(false);
        resetEncounter();
    }

    public void stop() {
        resetEncounter();
        kills.clear();
    }

    private void resetEncounter() {
        matchEnded();
        deathRays.clear();
        originCombat.reset();
        effects.clear();
        eastSide.clear();
        titanArena = usedFirstLightning = usedLastLightning = usedEclipse = false;
        eclipseAge = -1;
        landing.clear();
        phase = Phase.IDLE;
    }

    private void tickOrigin(List<ServerPlayerEntity> active) {
        // Wave 1 spawns after the original mob tick. P1 starts on the next world tick.
        if (phase == Phase.ORIGIN && world.getTime() == originSpawnTick) return;
        boolean large = originCombat.largeLightning();
        if (originCombat.tick(active) && large && phase == Phase.ORIGIN) terrain.authoredFloor(282);
        syncTarget(origin);
    }

    private void tickDeparture() {
        if (transition.age() == 60) {
            moveAudience(true);
            terrain.authoredFloor(287);
            transition.reachedTitanArena();
            titan = new OriginFighter(world, effects, equipment, true);
            effects.audience().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", titan.name), false));
            music.start(2);
        }
        if (transition.age() == 72) {
            titan.show(TITAN_ENTRY, 0);
            titanCombat.start(titan);
            syncTarget(titan);
        }
        if (transition.age() == 74) {
            transition.finish();
            phase = Phase.TITAN;
        }
    }

    private void tickTitan(List<ServerPlayerEntity> active) {
        if (eclipseAge < 0) {
            titanCombat.tick(active);
            syncTarget(titan);
            return;
        }
        titanCombat.tickCooldowns();
        ++eclipseAge;
        if (eclipseAge >= ECLIPSE_WARNING) {
            titan.body.setYaw(0);
            titan.body.setPitch(0);
            titan.body.setHeadYaw(0);
            titan.body.setBodyYaw(0);
            titan.body.setVelocity(Vec3d.ZERO);
        }
        if (eclipseAge == ECLIPSE_WARNING) warnEclipse();
        if (eclipseAge == ECLIPSE_LAUNCH) eclipse.summon(titan);
        if (eclipseAge == ECLIPSE_RECOVER) {
            eclipseAge = -1;
            titan.show(titan.body.getPos(), 0);
            effects.glow(titan.body, null);
            syncTarget(titan);
        }
    }

    private void warnEclipse() {
        eclipse.beginSlow(titan);
        effects.glow(titan.body, Formatting.DARK_RED);
        for (var viewer : effects.audience()) {
            viewer.sendMessage(Text.translatable("zb.zombie.titan.tellraw.0", titan.name, TitanEclipse.NAME), false);
            ArenaSound.personal(viewer, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            MatchNotices.laserWarning(viewer, Text.translatable("zb.zombie.titan.title.0"), 40);
        }
        var feet = titan.body.getPos();
        for (int pitch = 0; pitch <= 2; pitch++) effects.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, feet, 3, pitch);
        for (int pitch = 0; pitch <= 2; pitch++) effects.sound(SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, feet, 3, pitch);
    }

    private void tickReturn(List<ServerPlayerEntity> active) {
        switch (transition.age()) {
            case 54 -> origin.move(transition.returnSource(), origin.body.getYaw());
            case 60 -> {
                moveAudience(false);
                music.start(3);
            }
            case 66 -> origin.move(transition.returnTarget(), origin.body.getYaw());
            case 73 -> {
                origin.show(transition.returnTarget(), origin.body.getYaw());
                origin.restoreFinalHealthBar();
                transition.finish();
                phase = Phase.FINAL_ORIGIN;
                originCombat.start(origin, true);
                // The restored Origin gets its first P3 mob tick on the reveal frame.
                tickOrigin(active);
            }
            default -> { }
        }
    }

    private void moveAudience(boolean east) {
        titanArena = east;
        moveShops.accept(east ? 48 : 0);
        for (var player : effects.audience()) {
            shift.accept(player, east ? 48 : -48);
            eastSide.put(player.getUuid(), east);
        }
    }

    private void syncTarget(OriginFighter fighter) {
        if (fighter.tracked == fighter.exposed) return;
        fighter.tracked = fighter.exposed;
        if (fighter.tracked) guns.trackBoss(fighter.body, (player, gun, result) -> hit(fighter, player, gun, result),
                fighter.maxHealth, fighter.armor, false, () -> fighter.health,
                fighter == titan ? GunModule.TargetShape.EXTENDED : GunModule.TargetShape.STANDARD);
        else guns.suspendTarget(fighter.body);
    }

    private void hit(OriginFighter fighter, ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
        if (!fighter.exposed || phase == Phase.FAILED || phase == Phase.WON) return;
        if (fighter == titan && eclipseAge >= 0) return;
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        int damage = gun == null ? fighter.armor.reduce(60)
                : gun.healthDamage(fighter.armor, gunPercent.getAsInt(), critical, 100);
        if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
        CombatFeedback.reward(economy, player, powerups.gold(gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
        CombatFeedback.hurt(world, fighter.body, player, gun);
        if (fighter == titan) {
            fighter.health -= damage;
            fighter.syncHealth();
            if (!usedEclipse && fighter.health <= ECLIPSE_HEALTH) beginEclipse();
            else if (fighter.health <= 0) {
                returnFromTitan(player);
                return;
            }
            fighter.bar.damage(fighter.health);
            return;
        }
        if (originCombat.largeLightning()) {
            int floor = phase == Phase.FINAL_ORIGIN ? LAST_LIGHTNING : FIRST_LIGHTNING;
            int remaining = Math.max(floor, fighter.health - damage);
            if (remaining != fighter.health) {
                fighter.health = remaining;
                fighter.syncHealth();
                fighter.bar.damage(remaining);
            }
            return;
        }
        fighter.health -= damage;
        if (phase == Phase.ORIGIN && !usedFirstLightning && fighter.health <= FIRST_LIGHTNING) {
            usedFirstLightning = true;
            fighter.health = FIRST_LIGHTNING;
            originCombat.beginLargeLightning();
        } else if (phase == Phase.ORIGIN && fighter.health <= TRANSITION_HEALTH) {
            depart();
        } else if (phase == Phase.FINAL_ORIGIN && !usedLastLightning && fighter.health <= LAST_LIGHTNING) {
            usedLastLightning = true;
            fighter.health = LAST_LIGHTNING;
            originCombat.beginLargeLightning();
        } else if (phase == Phase.FINAL_ORIGIN && fighter.health <= 0) {
            win(player);
            return;
        }
        fighter.syncHealth();
        fighter.bar.damage(fighter.health);
    }

    private void depart() {
        origin.health = TRANSITION_HEALTH;
        origin.syncHealth();
        var outgoing = origin.body.getPos();
        originCombat.stop();
        origin.hide();
        syncTarget(origin);
        phase = Phase.TO_TITAN;
        transition.startToTitan(outgoing, PARKING, TITAN_ENTRY);
        origin.move(PARKING, origin.body.getYaw());
    }

    private void beginEclipse() {
        usedEclipse = true;
        eclipseAge = 0;
        titanCombat.cancel();
        titan.health = ECLIPSE_HEALTH;
        titan.syncHealth();
        titan.exposed = false;
        titan.move(ECLIPSE_PLATFORM, 0);
        titan.body.setAiDisabled(true);
        titan.body.setNoGravity(true);
        syncTarget(titan);
    }

    private void returnFromTitan(ServerPlayerEntity player) {
        killed(player, titan);
        var at = titan.body.getPos();
        effects.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 0);
        effects.sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, at, 2, 0);
        titanCombat.retire();
        remove(titan);
        titan = null;
        phase = Phase.TO_ORIGIN;
        transition.startToOrigin();
    }

    private void win(ServerPlayerEntity player) {
        killed(player, origin);
        var at = origin.body.getPos();
        originCombat.stop();
        remove(origin);
        origin = null;
        terrain.authoredFloor(292);
        deathRays.origin(at);
        phase = Phase.WON;
    }

    private void fail() { phase = Phase.FAILED; }

    private void killed(ServerPlayerEntity player, OriginFighter fighter) {
        if (player == null) return;
        recordKill(player.getUuid());
        effects.audience().forEach(viewer -> viewer.sendMessage(Text.translatable("zb.zombie.killed", player.getDisplayName(), fighter.name), false));
    }

    private void recordKill(UUID player) { kills.merge(player, 1, Integer::sum); }

    private void remove(OriginFighter fighter) {
        if (fighter == null) return;
        guns.untrack(fighter.body);
        fighter.remove();
    }
}
