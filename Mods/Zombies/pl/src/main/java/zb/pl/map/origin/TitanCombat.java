package zb.pl.map.origin;

import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.SkillDamage;

/** Titan rolls simultaneous follow-ups per teleport. Each cast owns its own clock and hit set. */
final class TitanCombat {
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final TitanStorm storm;
    private final TitanScatter scatter;
    private final TitanSword sword;
    private OriginFighter titan;
    private Vec3d destination;
    private int teleportAge = -1;
    private int teleportCooldown, lightningCooldown, meleeCooldown, heavyCooldown, arrivalGlow, comboAge;
    private boolean pendingSword, pendingScatter;

    TitanCombat(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage, SkillDamage.Sink lightningDamage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
        storm = new TitanStorm(world, effects, lightningDamage);
        scatter = new TitanScatter(world, damage);
        sword = new TitanSword(world, effects, damage);
    }

    void start(OriginFighter fighter) {
        titan = fighter;
        teleportCooldown = world.getRandom().nextBetween(40, 58);
        lightningCooldown = 390;
        meleeCooldown = 20;
        heavyCooldown = 11;
        beginArrivalGlow();
    }

    void tickStorm(List<ServerPlayerEntity> active) { storm.tick(active); }

    // These timers use the encounter clock, including the protected Eclipse cast.
    void tickCooldowns() {
        --lightningCooldown;
        --meleeCooldown;
        --heavyCooldown;
    }

    void tick(List<ServerPlayerEntity> active) {
        sword.tickFlights(active);
        ++comboAge;
        tickCooldowns();
        if (arrivalGlow > 0) {
            if (--arrivalGlow == 0) {
                OriginEffects.arrivalSlow(titan, false);
                updateGlow();
            } else effects.arrivalDust(titan.body.getPos(), true);
        }
        if (teleportAge >= 0) {
            if (titan.exposed) heavyMelee(active);
            --teleportCooldown;
            teleport(active);
            return;
        }
        var near = OriginTargeting.nearest(active, titan.body.getPos(), 80);
        boolean busy = scatter.active() || sword.casting();
        if (!busy) {
            melee(active);
            if (lightningCooldown <= 0) {
                storm.start();
                lightningCooldown = 360;
            }
        }
        if (scatter.active() && scatter.tick(titan, active)) updateGlow();
        if (sword.casting() && sword.tickCast(titan)) updateGlow();
        if (near != null) {
            if (pendingScatter && comboAge >= 20) {
                pendingScatter = false;
                arrivalGlow = 0;
                OriginEffects.arrivalSlow(titan, false);
                scatter.start(titan, near);
                updateGlow();
            }
            if (pendingSword && comboAge >= 40) {
                pendingSword = false;
                arrivalGlow = 0;
                OriginEffects.arrivalSlow(titan, false);
                sword.start(titan);
                updateGlow();
            }
        }
        if (!busy) --teleportCooldown;
        if (!busy && !scatter.active() && !sword.casting() && !pendingSword && !pendingScatter && teleportCooldown <= 0) startTeleport();
    }

    private void melee(List<ServerPlayerEntity> active) {
        var body = titan.body;
        if (titan.exposed && !body.isAiDisabled() && meleeCooldown <= 0) {
            var target = OriginTargeting.nearest(active, body.getPos(), 2);
            if (target != null) {
                meleeCooldown = 20;
                if (OriginTargeting.meleeHits(world, body.getPos().add(0, 1.3, 0), target)) damage.hit(target, 200, titan.name);
            }
        }
        if (titan.exposed) heavyMelee(active);
    }

    private void heavyMelee(List<ServerPlayerEntity> active) {
        if (heavyCooldown > 0) return;
        var at = titan.body.getPos();
        for (var player : active) {
            if (player.squaredDistanceTo(at) > 49) continue;
            heavyCooldown = 11;
            damage.hit(player, 160, titan.name);
        }
    }

    private void startTeleport() {
        var random = world.getRandom();
        pendingSword = random.nextInt(200) < 85;
        pendingScatter = random.nextInt(200) < 65;
        boolean queued = pendingSword || pendingScatter;
        teleportCooldown = queued ? random.nextBetween(62, 88) : random.nextBetween(47, 70);
        arrivalGlow = comboAge = teleportAge = 0;
        OriginEffects.arrivalSlow(titan, false);
        updateGlow();
        effects.teleportDebris(titan.body.getPos(), true);
    }

    private void teleport(List<ServerPlayerEntity> active) {
        ++teleportAge;
        if (teleportAge <= 5) effects.teleportDebris(titan.body.getPos(), true);
        if (teleportAge == 5) {
            effects.teleportDeparture(titan.body.getPos(), true);
            destination = OriginGeometry.destination(world, active, true).orElse(null);
            if (destination == null) {
                // The leading cues and already rolled follow-ups remain, but Titan never hides or jumps to an unsafe point.
                finishTeleport();
                return;
            }
            titan.hide();
            titan.move(OriginEncounter.P2_CENTER.subtract(0, 19, 0), titan.body.getYaw());
        }
        if (teleportAge >= 6) effects.teleportDebris(destination, true);
        if (teleportAge == 12) {
            titan.show(destination, titan.body.getYaw());
            beginArrivalGlow();
        }
        if (teleportAge >= 13) finishTeleport();
    }

    private void beginArrivalGlow() {
        arrivalGlow = 7;
        OriginEffects.arrivalSlow(titan, true);
        updateGlow();
    }

    private void finishTeleport() {
        destination = null;
        teleportAge = -1;
    }

    private void updateGlow() {
        if (scatter.active()) effects.glow(titan.body, Formatting.WHITE);
        else if (sword.charging()) effects.glow(titan.body, Formatting.AQUA);
        else effects.glow(titan.body, arrivalGlow > 0 ? Formatting.RED : null);
    }

    void cancel() {
        if (titan == null) return;
        sword.clear(titan);
        effects.glow(titan.body, null);
        pendingSword = pendingScatter = false;
        scatter.clear(titan);
        finishTeleport();
        arrivalGlow = 0;
        OriginEffects.arrivalSlow(titan, false);
    }

    void retire() {
        cancel();
        titan = null;
    }

    void clear() {
        retire();
        storm.clear();
    }

}
