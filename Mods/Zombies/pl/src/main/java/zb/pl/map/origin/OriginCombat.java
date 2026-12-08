package zb.pl.map.origin;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.UUID;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.powerup.PowerupModule;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Origin's shared cooldown order, teleport, and short melee for both appearances. */
final class OriginCombat {
    private static final DustColorTransitionParticleEffect BRUTALITY_SLASH =
            new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 0.8f);
    private static final BlockStateParticleEffect BRUTALITY_DEBRIS =
            new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final OriginLightning lightning;
    private final OriginTools tools;
    private final OriginPursuit pursuit;
    private final OriginRobots robots;
    private OriginFighter boss;
    private boolean finale, pendingLightning;
    private int teleportAge, teleportCooldown, glowAge;
    private int lightningCooldown, swordCooldown, shovelCooldown, pickaxeCooldown, laserCooldown, meleeCooldown, pulse;
    private Vec3d destination;

    OriginCombat(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage, SkillDamage.Sink lightningDamage,
                 SkillDamage.Sink forcedDown, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                 ToIntFunction<Vec3d> livingMembers) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
        lightning = new OriginLightning(world, effects, lightningDamage);
        tools = new OriginTools(world, effects, damage);
        pursuit = new OriginPursuit(world, effects, damage, forcedDown);
        robots = new OriginRobots(world, effects, guns, economy, powerups, livingMembers);
    }

    void start(OriginFighter fighter, boolean finale) {
        boss = fighter;
        this.finale = finale;
        lightningCooldown = finale ? 80 : 180;
        swordCooldown = finale ? 80 : 480;
        shovelCooldown = 100;
        pickaxeCooldown = 200;
        laserCooldown = 320;
        meleeCooldown = pulse = 20;
        teleportAge = finale ? 0 : 1;
        teleportCooldown = 0;
        pursuit.reset();
        robots.start(finale);
    }

    void beginLargeLightning() { pendingLightning = true; }
    boolean largeLightning() { return pendingLightning || lightning.large(); }
    int robotsAlive() { return robots.alive(); }
    int robotKills(UUID player) { return robots.kills(player); }

    boolean slash(ServerPlayerEntity player, Entity target) { return robots.slash(player, target); }

    /** Returns true when the large lightning cast releases its health floor. */
    boolean tick(List<ServerPlayerEntity> active) {
        robots.tick(boss);
        if (finale) pursuit.clock(boss, active);
        tools.tickProjectiles(active);
        if (pursuit.active()) {
            if (pursuit.tick(boss, active) && OriginTargeting.nearest(active, boss.body.getPos(), 80) != null) {
                if (world.getRandom().nextBoolean()) {
                    tools.laser.start(boss);
                    laserCooldown = 520;
                } else {
                    lightning.start(boss, false);
                }
            }
            return false;
        }
        if (glowAge > 0) {
            if (--glowAge == 0) clearGlow();
            else {
                effects.arrivalDust(boss.body.getPos(), false);
                if (glowAge == 1) effects.glow(boss.body, Formatting.WHITE);
            }
        }
        --lightningCooldown;
        --swordCooldown;
        --shovelCooldown;
        --pickaxeCooldown;
        --laserCooldown;
        --meleeCooldown;
        if (teleportAge != 0) {
            teleport(active);
            return false;
        }
        boolean swing = melee(active);
        if (brutality(active)) swing = true;
        if (swing) boss.body.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        boolean volleyWasActive = tools.volleying();
        tools.tickVolley(boss, active);
        if (lightning.active()) {
            boolean large = lightning.large();
            if (!lightning.tick(boss, active)) return false;
            lightningCooldown = world.getRandom().nextBetween(120, 180);
            teleportCooldown = 20;
            return large;
        }
        if (tools.laser.casting()) {
            tools.laser.tickCast(boss, active);
            return false;
        }
        if (pendingLightning) {
            pendingLightning = false;
            tools.endVolley(boss);
            clearGlow();
            lightning.start(boss, true);
            return false;
        }
        if (lightningCooldown <= 0) {
            clearGlow();
            lightning.start(boss, false);
            return false;
        }
        if (volleyWasActive) {
            countDownToTeleport();
            return false;
        }
        if (finale && pursuit.canDash(boss, active)) {
            clearGlow();
            pursuit.startDash(boss, active);
        } else if (swordCooldown <= 0 && tools.sword(boss, active)) {
            swordCooldown = world.getRandom().nextBetween(440, 600);
        } else if (laserCooldown <= 0 && OriginTargeting.nearest(active, boss.body.getPos(), 80) != null) {
            clearGlow();
            tools.laser.start(boss);
            laserCooldown = 520;
        } else if (pickaxeCooldown <= 0) {
            pickaxeCooldown = tools.pickaxeCapacity() && tools.volley(boss, active) ? 700 : 20;
        } else if (shovelCooldown <= 0 && tools.volley(boss, active)) {
            shovelCooldown = 220;
        } else {
            countDownToTeleport();
        }
        return false;
    }

    private void countDownToTeleport() {
        if (--teleportCooldown > 0) return;
        tools.endVolley(boss);
        clearGlow();
        teleportAge = 1;
    }

    private boolean melee(List<ServerPlayerEntity> active) {
        if (meleeCooldown > 0 || !boss.exposed || boss.body.isAiDisabled()) return false;
        var at = boss.body.getPos();
        var target = OriginTargeting.nearest(active, at, 2);
        if (target == null) return false;
        meleeCooldown = 20;
        if (OriginTargeting.meleeHits(world, at.add(0, 1.3, 0), target)) damage.hit(target, 200, boss.name);
        return true;
    }

    private boolean brutality(List<ServerPlayerEntity> active) {
        if (--pulse > 0) return false;
        pulse = 20;
        var at = boss.body.getPos();
        boolean struck = false;
        for (var player : active) {
            if (player.squaredDistanceTo(at) > 4) continue;
            struck = true;
            var feet = player.getPos();
            effects.sound(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, feet, 1.5f, 1);
            effects.sound(SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, feet, 1.5f, 1.7f);
            effects.sound(SoundEvents.BLOCK_PISTON_EXTEND, feet, 1.5f, 1.7f);
            effects.sound(SoundEvents.BLOCK_GLASS_BREAK, feet, 1.5f, 2);
            effects.sound(SoundEvents.BLOCK_CHORUS_FLOWER_GROW, feet, 1.5f, 1);
            brutalityParticles(feet);
            damage.hit(player, 150, boss.name);
        }
        return struck;
    }

    private void brutalityParticles(Vec3d feet) {
        var height = feet.add(0, 1.35, 0);
        float yaw = OriginTargeting.Rotation.facing(height, boss.body.getEyePos()).yaw();
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var up = FunctionLaserEffects.forward(yaw, -90);
        var left = forward.crossProduct(up).negate();
        var center = height.add(forward);
        for (int line = 0; line <= 1; line++) {
            for (int sample = -14; sample <= 14; sample++) {
                double longAxis = Math.round(sample * Math.sqrt(3) * 50) * 0.001;
                double shortAxis = sample * 0.05;
                double x = line == 0 ? longAxis : -shortAxis;
                double y = line == 0 ? shortAxis : longAxis;
                var point = center.add(up.multiply(y).add(left.multiply(x)));
                PlParticles.otherFullWithin(world, BRUTALITY_SLASH, true, center, 48, point, 1, 0, 0, 0, 0);
            }
        }
        PlParticles.otherFullWithin(world, BRUTALITY_DEBRIS, true, feet, 48, feet.add(0, 1.3, 0), 20, 0, 0, 0, 0);
    }

    private void teleport(List<ServerPlayerEntity> active) {
        if (teleportAge <= 6) effects.teleportDebris(boss.body.getPos(), false);
        if (teleportAge == 6) {
            var at = boss.body.getPos();
            destination = OriginGeometry.destination(world, active, false).orElse(null);
            // The original continues its visible departure cue and retries once per tick until the grid is usable.
            if (destination == null) return;
            effects.teleportDeparture(at, false);
            boss.hide();
            boss.move(OriginEncounter.PARKING, boss.body.getYaw());
        } else if (teleportAge > 6) {
            effects.teleportDebris(destination, false);
            effects.sound(SoundEvents.ENTITY_MAGMA_CUBE_HURT, destination, 1.5f, 1);
            if (teleportAge == 13) {
                boss.show(destination, boss.body.getYaw());
                effects.glow(boss.body, Formatting.RED);
                glowAge = 8;
                OriginEffects.arrivalSlow(boss, true);
            } else if (teleportAge == 14) {
                teleportAge = 0;
                destination = null;
                teleportCooldown = world.getRandom().nextBetween(36, 66);
                return;
            }
        }
        ++teleportAge;
    }

    private void endArrivalSlow() {
        glowAge = 0;
        OriginEffects.arrivalSlow(boss, false);
    }

    private void clearGlow() {
        endArrivalSlow();
        effects.glow(boss.body, null);
    }

    void stop() {
        if (boss != null) {
            clearGlow();
            tools.clear(boss);
            pursuit.clear(boss);
        }
        lightning.clear();
        robots.pause();
        pendingLightning = false;
        destination = null;
        teleportAge = 0;
        boss = null;
    }

    void reset() { robots.reset(); }
}
