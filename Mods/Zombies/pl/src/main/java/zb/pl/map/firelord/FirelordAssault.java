package zb.pl.map.firelord;

import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** The Firelord's ordinary ranged cycle. Shield return is driven by the encounter. */
final class FirelordAssault {
    private enum Move { PENDING, AFTER_TRAVEL, OTHER, COMBO, CHARGING, CHARGE_WAIT }
    private final ServerWorld world;
    private final FirelordArena arena;
    private final FirelordVisuals visuals;
    private final FirelordProjectiles shots;
    private final FirelordBeams beams;
    private final IntConsumer heat;
    private final ZombieEntity body;
    private Move move = Move.PENDING;
    private Vec3d aim = new Vec3d(0, 0, 1);
    private Team glow;
    private boolean madeCharge, owesCharge, doubleNext;
    private int travelCount = 1;
    private int ticks, drops, nextDrop, remainingCharges, beamTargets;

    FirelordAssault(ServerWorld world, FirelordArena arena, FirelordVisuals visuals, FirelordProjectiles shots,
                    FirelordBeams beams, ZombieEntity body, IntConsumer heat) {
        this.world = world;
        this.arena = arena;
        this.visuals = visuals;
        this.shots = shots;
        this.beams = beams;
        this.body = body;
        this.heat = heat;
    }

    boolean busy() {
        return switch (move) {
            case PENDING, COMBO, CHARGING, CHARGE_WAIT -> true;
            default -> false;
        };
    }

    void landed() {
        travelCount++;
        change(Move.PENDING);
    }

    void reset() {
        stopCharging();
        change(Move.OTHER);
    }

    Vec3d tick(List<ServerPlayerEntity> active, boolean thirdPhase, boolean circle) {
        var eligible = active.stream().filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
        var target = nearest(eligible, 32);
        if (body.getTarget() != target) body.setTarget(target);
        ticks++;
        if (move == Move.CHARGING) {
            tickCharge(nearest(eligible, 40));
            return null;
        }
        if (move == Move.CHARGE_WAIT) {
            var chargeTarget = nearest(eligible, 40);
            if (ticks >= 20 && chargeTarget != null) startCharge(chargeTarget);
            return null;
        }
        if (target == null) return null;
        switch (move) {
            case PENDING -> {
                if (ticks >= 4) {
                    throwFlames(eligible, thirdPhase);
                    change(Move.AFTER_TRAVEL);
                }
            }
            case AFTER_TRAVEL -> {
                if (ticks >= 30) {
                    int choice = owesCharge && travelCount >= 2 ? 2 : world.getRandom().nextInt(travelCount >= 2 ? 3 : 2);
                    if (!madeCharge && travelCount >= 2) owesCharge = true;
                    if (choice == 0) return circle ? null : arena.landing(body.getPos(), eligible);
                    if (choice == 1) combo(thirdPhase);
                    if (choice == 2) beginChargeVolley(nearest(eligible, 40), thirdPhase);
                }
            }
            case OTHER -> {
                if (ticks >= 30) {
                    if (world.getRandom().nextBoolean()) return circle ? null : arena.landing(body.getPos(), eligible);
                    throwFlames(eligible, thirdPhase);
                    combo(thirdPhase);
                }
            }
            case COMBO -> {
                if (ticks >= nextDrop) {
                    shots.drop(body.getPos(), eligible, thirdPhase);
                    if (--drops == 0) change(Move.OTHER);
                    else {
                        ticks = 0;
                        nextDrop = 21;
                    }
                }
            }
            default -> { }
        }
        return null;
    }

    private ServerPlayerEntity nearest(List<ServerPlayerEntity> players, int radius) {
        return players.stream().filter(player -> player.squaredDistanceTo(body) <= radius * radius)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(body))).orElse(null);
    }

    private void combo(boolean thirdPhase) {
        drops = thirdPhase ? 3 : 2;
        nextDrop = 32;
        change(Move.COMBO);
    }

    private void throwFlames(List<ServerPlayerEntity> players, boolean thirdPhase) {
        shots.volley(body.getPos().add(0, 1.7, 0), players, thirdPhase);
    }

    private void beginChargeVolley(ServerPlayerEntity target, boolean eclipse) {
        remainingCharges = eclipse && doubleNext ? 2 : 1;
        beamTargets = eclipse ? remainingCharges == 2 ? 3 : 2 : 1;
        if (eclipse) doubleNext = !doubleNext;
        startCharge(target);
    }

    private void startCharge(ServerPlayerEntity target) {
        if (target != null) {
            var vector = target.getPos().subtract(body.getPos());
            float yaw = (float) Math.toDegrees(Math.atan2(-vector.x, vector.z));
            body.setYaw(yaw);
            body.setHeadYaw(yaw);
            body.setBodyYaw(yaw);
            aim = Vec3d.fromPolar(0, yaw);
        }
        body.setAiDisabled(true);
        body.setVelocity(Vec3d.ZERO);
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        body.setGlowing(true);
        Scoreboard board = world.getScoreboard();
        glow = board.getTeam("pl_firelord_glow");
        if (glow == null) glow = board.addTeam("pl_firelord_glow");
        glow.setColor(Formatting.YELLOW);
        board.addScoreHolderToTeam(body.getNameForScoreboard(), glow);
        visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, body.getPos(), 1.5f, 2);
        visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, body.getPos(), 1.5f, 1);
        change(Move.CHARGING);
    }

    private void tickCharge(ServerPlayerEntity target) {
        var from = body.getPos().add(0, 1.74, 0);
        if (ticks <= 20) shots.showCharge(from, aim, ticks - 1);
        if (ticks == 1) visuals.particle(ParticleTypes.EXPLOSION, from, 1, 0, 0);
        if (ticks < 40) return;
        int targets = remainingCharges == 1 ? beamTargets : 0;
        shots.charged(from.add(0, -0.04, 0), aim, target != null);
        if (targets > 0) beams.schedule(body.getPos(), targets);
        heat.accept(3);
        if (target != null) {
            travelCount = 0;
            madeCharge = true;
            owesCharge = false;
        }
        stopCharging();
        change(--remainingCharges > 0 ? Move.CHARGE_WAIT : Move.OTHER);
    }

    private void stopCharging() {
        if (move != Move.CHARGING) return;
        body.setGlowing(false);
        body.setAiDisabled(false);
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        if (glow != null) {
            world.getScoreboard().removeTeam(glow);
            glow = null;
        }
    }

    private void change(Move next) {
        move = next;
        ticks = 0;
    }
}
