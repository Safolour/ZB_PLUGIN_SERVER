package zb.pl.map.guardian;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.presentation.FloatingHealth;

/** Surfacing, health and attack state for one of the two R30 guardians. */
final class GuardianFighter {
    static final int MAX_HEALTH = 100_000;
    private static final String CRIMSON_NAME = "zb.zombie.name.crimsonguardian";
    private static final String WARPED_NAME = "zb.zombie.name.warpedguardian";

    enum Move {
        TRAVEL(0), SUSPENSE(40), SHOCKWAVE(120), MISSILE(120), LASER(200), TWILIGHT(10),
        ECLIPSE(100), ATTRACT(200), LABYRINTH(150);
        final int interval;
        Move(int interval) { this.interval = interval; }
    }

    private static final List<Move> CRIMSON = List.of(Move.TRAVEL, Move.SUSPENSE, Move.TRAVEL, Move.SHOCKWAVE,
            Move.TRAVEL, Move.SUSPENSE, Move.TRAVEL, Move.LASER, Move.TRAVEL, Move.TRAVEL, Move.MISSILE, Move.TRAVEL);
    private static final List<Move> WARPED = List.of(Move.TRAVEL, Move.TWILIGHT, Move.ECLIPSE, Move.TRAVEL, Move.ATTRACT,
            Move.TWILIGHT, Move.TRAVEL, Move.LASER, Move.TRAVEL, Move.LABYRINTH, Move.TRAVEL);

    private final ServerWorld world;
    private final GuardianEntity body;
    private final FloatingHealth bar;
    private final CombatArmor armor;
    private final boolean warped;
    private final int phase;
    private final int lowerLimit;
    private final CrimsonShockwave shockwaves;
    private final WarpedAttract attract;
    private final CrimsonMissiles missiles;
    private final SuspenseGuardians suspense;
    private final WarpedTwilight twilight;
    private final WarpedEclipse eclipse;
    private final WarpedLabyrinth labyrinth;
    private final GuardianTravel travel;
    private final GuardianLasers lasers;
    private final GuardianShields shields;
    private final GuardianPulseVisuals visuals;
    private final Runnable warnMoving;
    private int health;
    private Vec3d ascentPosition;
    private boolean surfaced;
    private Move move;
    private int moveIndex;
    private int moveTicks;
    private int soloTravelDelay;
    private GuardianLasers.Charge beamCharge;
    private int missileYaw;
    private boolean shield;

    GuardianFighter(ServerWorld world, Vec3d position, boolean warped, int phase, int health,
                    int lowerLimit, String tag, Consumer<Entity> spawn, CrimsonShockwave shockwaves, WarpedAttract attract,
                    CrimsonMissiles missiles, SuspenseGuardians suspense, WarpedTwilight twilight, WarpedEclipse eclipse,
                    WarpedLabyrinth labyrinth, GuardianLasers lasers, GuardianShields shields, GuardianTerrain terrain,
                    GuardianPulseVisuals visuals, Runnable warnMoving) {
        this.world = world;
        this.warped = warped;
        this.phase = phase;
        this.health = health;
        this.lowerLimit = lowerLimit;
        this.ascentPosition = position;
        armor = new CombatArmor(phase == 2 || phase == 3 ? 50 : 0);
        armor.setPoints(0);
        this.shockwaves = shockwaves;
        this.attract = attract;
        this.missiles = missiles;
        this.suspense = suspense;
        this.twilight = twilight;
        this.eclipse = eclipse;
        this.labyrinth = labyrinth;
        this.lasers = lasers;
        this.shields = shields;
        this.warnMoving = warnMoving;
        this.visuals = visuals;
        var type = warped ? EntityType.ELDER_GUARDIAN : EntityType.GUARDIAN;
        body = type.create(world, SpawnReason.COMMAND);
        if (body == null) throw new IllegalStateException("Could not create PL guardian");
        ActorVisibility.setCombatName(body, Text.translatable(warped ? WARPED_NAME : CRIMSON_NAME).withColor(warped ? 0x008b8b : 0xdc143c));
        body.setAiDisabled(true);
        body.setInvulnerable(true);
        body.setSilent(true);
        body.setNoGravity(true);
        body.setPersistent();
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        if (!warped) body.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(2.5);
        body.refreshPositionAndAngles(position.x, position.y, position.z, 0, 0);
        body.addCommandTag("zb.pl.guardian_boss");
        body.addCommandTag("zb.pl.debug_clear_mob");
        MobHealthView.sync(body, health, MAX_HEALTH);
        spawn.accept(body);
        bar = new FloatingHealth(world, body, 30, MAX_HEALTH, warped ? 2.35 : 2.5, 5, 5, tag, spawn);
        bar.tick(health);
        bar.visible(false);
        travel = new GuardianTravel(world, body, terrain, visuals, bar::visible, warped, phase);
    }

    GuardianEntity body() { return body; }
    Entity bar() { return bar.entity(); }
    CombatArmor armor() { return armor; }
    int health() { return health; }
    boolean warped() { return warped; }
    boolean shielded() { return shield; }
    boolean spent() { return shield || defeated(); }
    boolean defeated() { return health <= 0 || !body.isAlive() || body.isRemoved(); }
    boolean surfaced() { return surfaced; }
    boolean traveling() { return !defeated() && move == Move.TRAVEL; }
    boolean hittable() { return surfaced() && !spent(); }
    boolean soloCooldownFinished() { return defeated() || move == null && soloTravelDelay == 0; }

    boolean hurt(int damage) {
        if (!hittable()) return false;
        health = Math.max(lowerLimit > 0 ? 1 : 0, health - damage);
        MobHealthView.sync(body, health, MAX_HEALTH);
        bar.damage();
        bar.tick(health);
        if (lowerLimit > 0 && health <= lowerLimit) {
            shield = true;
            armor.setPoints(100);
            shields.protect(body, warped);
        }
        return true;
    }

    void tick(List<ServerPlayerEntity> players) {
        if (defeated()) return;
        bar.tick(health);
        var closest = nearest(players, body.getPos());
        if (!surfaced) {
            floatUp();
            return;
        }
        if (closest == null) return;
        if (soloTravelDelay > 0 && --soloTravelDelay > 0) return;
        if (move == null && !paired() && !shield) beginSolo(closest, players);
        if (move == null) return;
        moveTicks++;
        if (move == Move.TRAVEL) {
            if (travel.tick(moveTicks)) {
                if (!paired()) soloTravelDelay = 19;
                move = null;
            }
            return;
        }
        switch (move) {
            case SUSPENSE, TWILIGHT -> { }
            case SHOCKWAVE -> shockwaves.cast(body, moveTicks);
            case ATTRACT -> attract.cast(body, moveTicks);
            case MISSILE -> tickMissiles(closest);
            case LASER -> beamCharge.tick(closest);
            case ECLIPSE -> eclipse.cast(body, phase, moveTicks, closest);
            case LABYRINTH -> labyrinth.cast(body, phase, moveTicks);
        }
        if (moveTicks >= duration() && (phase != 4 || move != Move.LASER)) {
            body.setGlowing(false);
            move = null;
        }
    }

    private int duration() {
        if (move == Move.LASER && phase == 3) return 300;
        if (move != Move.SHOCKWAVE) return move.interval;
        return phase == 0 ? 139 : phase == 2 ? 160 : 200;
    }

    private void floatUp() {
        // The old ride anchor climbed by 0.1 each tick, regardless of current or collision on the rider.
        ascentPosition = ascentPosition.add(0, 0.1, 0);
        body.setVelocity(Vec3d.ZERO);
        body.setPosition(ascentPosition);
        int threshold = phase == 0 ? 912 : (int) (GuardianTravel.travelHeight(phase) * 10);
        if (MathHelper.floor(ascentPosition.y * 10) < threshold) return;
        surfaced = true;
        bar.visible(true);
        surfaceEffects(ascentPosition);
    }

    void sink(int age) {
        if (body.isRemoved()) return;
        var at = body.getPos();
        if (age == 31 || age == 41) visuals.ringOfFire(at);
        if (age == 40) bar.visible(false);
        if (age >= 31) body.setPosition(at.add(0, age <= 35 ? 0.1 : -0.2, 0));
        bar.tick(health);
        if (age == 60) surfaceEffects(body.getPos());
    }

    private void surfaceEffects(Vec3d at) {
        sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT, at, 10, 1);
        sound(SoundEvents.ITEM_BUCKET_FILL_LAVA, at, 10, 1);
        visuals.ringOfFire(at);
    }

    void clear() {
        body.discard();
        bar.clear();
    }

    private boolean paired() { return phase == 2 || phase == 3; }

    private void beginSolo(ServerPlayerEntity closest, List<ServerPlayerEntity> players) {
        var plan = warped ? WARPED : CRIMSON;
        var action = phase == 4 ? Move.LASER : plan.get(moveIndex++ % plan.size());
        if (action == Move.SUSPENSE && !suspense.canSummon(phase)) {
            moveIndex++;
            action = Move.MISSILE;
        }
        begin(action, closest, players);
    }

    void begin(Move action, List<ServerPlayerEntity> players) {
        if (action == null || defeated()) return;
        var closest = nearest(players, body.getPos());
        if (closest != null) begin(action, closest, players);
    }

    private void begin(Move action, ServerPlayerEntity closest, List<ServerPlayerEntity> players) {
        move = action;
        moveTicks = 0;
        body.setGlowing(move != Move.TRAVEL);
        var at = body.getPos();
        switch (move) {
            case TRAVEL -> {
                travel.start();
                if (!warped) warnMoving.run();
            }
            case LASER -> beamCharge = lasers.start(body, warped, phase == 4);
            case SHOCKWAVE -> {
                turn(at, closest.getPos().subtract(at));
                shockwaves.start(body);
            }
            case ATTRACT -> {
                turn(at, closest.getPos().subtract(at));
                attract.start(body);
            }
            case MISSILE -> {
                missiles.start(body);
                faceMissileTarget(closest);
            }
            case SUSPENSE -> suspense.summon(body, phase);
            case TWILIGHT -> twilight.battle(phase);
            case ECLIPSE -> eclipse.start(body, phase);
            case LABYRINTH -> labyrinth.start(phase, players);
            default -> { }
        }
    }

    private void tickMissiles(ServerPlayerEntity target) {
        switch (moveTicks) {
            case 16, 36, 56 -> faceMissileTarget(target);
            case 20, 40, 60 -> {
                missiles.cast(body, phase, moveTicks, missileYaw);
                faceMissileTarget(target);
            }
            case 70 -> body.setGlowing(false);
            default -> { }
        }
    }

    private void faceMissileTarget(ServerPlayerEntity target) {
        missileYaw = CrimsonMissiles.aim(body.getPos(), target.getPos());
        body.setYaw(missileYaw);
        body.setHeadYaw(missileYaw);
        body.setBodyYaw(missileYaw);
    }

    private void turn(Vec3d at, Vec3d direction) {
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        body.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
        body.setHeadYaw(yaw);
    }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> players, Vec3d pos) {
        return players.stream().min(Comparator.comparingDouble(player -> player.squaredDistanceTo(pos))).orElse(null);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }
}
