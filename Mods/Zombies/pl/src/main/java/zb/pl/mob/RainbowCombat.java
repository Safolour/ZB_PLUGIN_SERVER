package zb.pl.mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Runs the original fire schedules for the four Rainbow gunner variants. */
final class RainbowCombat {
    private static final Text NAME = Text.translatable("zb.zombie.name.rainbowzombie");
    private static final int[] COLORS = {0xffff0000, 0xff00ff00, 0xff0000ff, 0xffffff00, 0xff00ffff, 0xff7f00ff, 0xffff7f00};
    private static final int[] SPREAD = {0, 3, -3, 6, -6, 9, -9};
    private final ServerWorld world;
    private final CreationGear gear;
    private final MapHazardDamage.Router damage;
    private final ObjIntConsumer<ServerPlayerEntity> chipRedHealth;
    private final RainbowRockets rockets;
    private final Map<MobEntity, Gunner> gunners = new HashMap<>();
    private final Map<MobEntity, Integer> rgbFrames = new HashMap<>();

    RainbowCombat(ServerWorld world, CreationGear gear, MapHazardDamage.Router damage, ObjIntConsumer<ServerPlayerEntity> chipRedHealth) {
        this.world = world;
        this.gear = gear;
        this.damage = damage;
        this.chipRedHealth = chipRedHealth;
        rockets = new RainbowRockets(world, damage);
    }

    void prepare(MobEntity owner, MobSpec spec) {
        gear.equip(owner, spec.id);
        if (spec == MobSpec.RAINBOW_RGB) {
            ActorVisibility.setCombatName(owner, Text.translatable("zb.zombie.name.rgb"));
            rgbFrames.put(owner, RainbowArmor.SPAWN_FRAME);
            return;
        }
        ActorVisibility.setCombatName(owner, NAME);
        gunners.put(owner, new Gunner(Arms.of(spec)));
    }

    void tickFighter(MobEntity owner, List<ServerPlayerEntity> active) {
        if (rgbFrames.computeIfPresent(owner, (mob, frame) -> RainbowArmor.inventory(mob, frame, true)) != null) return;
        var state = gunners.get(owner);
        if (state == null) return;
        state.dyeFrame = RainbowArmor.inventory(owner, state.dyeFrame, false);
        if (state.counter > 0) --state.counter;
        if (!(owner.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)) return;
        var arm = state.arm;
        double squared = target.squaredDistanceTo(owner);
        if (squared <= arm.hold * arm.hold) owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false));
        if (squared > arm.range * arm.range) return;
        state.counter += 2;
        if (arm == Arms.SNIPER && state.counter <= 140 && world.getRandom().nextInt(5) == 0) state.counter += 2;
        if (state.counter == arm.first || arm == Arms.RIFLE && (state.counter == 106 || state.counter == 112)) {
            shoot(owner, arm, target, active);
        }
        if (state.counter >= (arm == Arms.RIFLE ? 112 : arm.first)) state.counter = 0;
    }

    void tick(List<ServerPlayerEntity> players) { rockets.tick(players); }
    void onLoad(Entity entity) { rockets.onLoad(entity); }

    void remove(MobEntity entity) {
        gunners.remove(entity);
        rgbFrames.remove(entity);
    }

    void clear() {
        rockets.clear();
        gunners.clear();
        rgbFrames.clear();
    }

    private void shoot(MobEntity owner, Arms arm, ServerPlayerEntity target, List<ServerPlayerEntity> active) {
        var feet = owner.getPos();
        var targetFeet = target.getPos();
        var from = feet.add(0, 1.8, 0);
        if (arm == Arms.ROCKET) {
            rockets.launch(feet, targetFeet);
            return;
        }
        if (arm == Arms.SHOTGUN) {
            ArenaSound.at(world, feet, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.RECORDS, 1.5f, 2);
            for (int yaw : SPREAD) {
                trace(owner, from, FunctionLaserEffects.forward(owner.getYaw() + yaw, owner.getPitch()), arm, active);
            }
            return;
        }
        var cue = arm == Arms.RIFLE ? SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST_FAR;
        ArenaSound.at(world, feet, cue, SoundCategory.RECORDS, arm == Arms.RIFLE ? 1.5f : 5, arm == Arms.RIFLE ? 2 : 0);
        trace(owner, from, FunctionLaserEffects.face(feet, targetFeet), arm, active);
    }

    private void trace(MobEntity owner, Vec3d at, Vec3d aim, Arms arm, List<ServerPlayerEntity> active) {
        var color = new DustParticleEffect(COLORS[world.getRandom().nextInt(COLORS.length)], 0.8f);
        var halfStep = aim.multiply(0.5);
        for (int remaining = arm.trace; remaining > 0; --remaining) {
            PlParticles.otherLevels(world, color, at, 1, -1, 0);
            PlParticles.otherLevels(world, color, at.add(halfStep), 1, -1, 0);
            // Legacy wrote its block result to the temporary marker, leaving the ray loop running.
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) return;
            var contact = at.subtract(0, 1.5, 0);
            boolean struck = false;
            for (var player : active) {
                if (!eligible(player) || player.squaredDistanceTo(contact) > 1) continue;
                if (arm == Arms.SHOTGUN) chipRedHealth.accept(player, 16);
                damage.hitFrom(arm.hazard, owner, player, arm.damage);
                struck = true;
            }
            if (struck) {
                if (arm != Arms.SNIPER) return;
                remaining = 16;
            }
            at = at.add(aim);
        }
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private enum Arms {
        RIFLE(10, 7, 100, 16, MapHazardDamage.Hazard.RAINBOW_RIFLE, 80),
        SHOTGUN(5, 3, 60, 7, MapHazardDamage.Hazard.RAINBOW_SHOTGUN, 80),
        SNIPER(28, 25, 150, 31, MapHazardDamage.Hazard.RAINBOW_SNIPER, 120),
        ROCKET(25, 20, 100, 0, null, 0);

        final int range, hold, first, trace, damage;
        final MapHazardDamage.Hazard hazard;

        Arms(int range, int hold, int first, int trace, MapHazardDamage.Hazard hazard, int damage) {
            this.range = range;
            this.hold = hold;
            this.first = first;
            this.trace = trace;
            this.hazard = hazard;
            this.damage = damage;
        }

        static Arms of(MobSpec spec) {
            return switch (spec) {
                case RAINBOW_RIFLE -> RIFLE;
                case RAINBOW_SHOTGUN -> SHOTGUN;
                case RAINBOW_SNIPER -> SNIPER;
                case RAINBOW_ROCKET -> ROCKET;
                default -> throw new IllegalArgumentException(spec.id);
            };
        }
    }

    private static final class Gunner {
        final Arms arm;
        int counter;
        int dyeFrame = RainbowArmor.SPAWN_FRAME;
        Gunner(Arms arm) { this.arm = arm; }
    }
}
