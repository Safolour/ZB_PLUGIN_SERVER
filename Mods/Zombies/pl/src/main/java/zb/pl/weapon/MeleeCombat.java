package zb.pl.weapon;

import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.KnifeModule;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Owns melee input coalescing and the short contact trace used by swings. */
public final class MeleeCombat {
    static final CombatStrike.Skill HIT = new CombatStrike.Skill(60, 10);
    private static final int STEPS = 12;
    private static final double STEP_LENGTH = 0.25;
    private final Map<ServerPlayerEntity, LivingEntity> input = new LinkedHashMap<>();
    private final GunModule targets;
    private final KnifeModule knives;
    private final Puncher puncher;
    private final Predicate<ServerPlayerEntity> active;

    public MeleeCombat(GunModule targets, KnifeModule knives, Puncher puncher, Predicate<ServerPlayerEntity> active) {
        this.targets = targets;
        this.knives = knives;
        this.puncher = puncher;
        this.active = active;
    }

    public void swing(ServerPlayerEntity player) {
        if (canAttack(player)) input.putIfAbsent(player, null);
    }

    public void attack(ServerPlayerEntity player, Entity target) {
        if (!canAttack(player)) return;
        if (target instanceof LivingEntity living && targets.hittable(living)) input.putIfAbsent(player, living);
        else input.putIfAbsent(player, null);
    }

    public void tick() {
        for (var request : input.entrySet()) settle(request.getKey(), request.getValue());
        input.clear();
    }

    private boolean canAttack(ServerPlayerEntity player) {
        return !player.isRemoved() && active.test(player) && (knives.held(player) || puncher.held(player))
                && !knives.guarding(player) && !player.hasStatusEffect(StatusEffects.WEAKNESS);
    }

    private void settle(ServerPlayerEntity player, LivingEntity directContact) {
        if (!canAttack(player)) return;
        var victim = directContact != null && directContact.getWorld() == player.getWorld()
                && targets.hittable(directContact) ? directContact : trace(player);
        if (victim == null) return;
        boolean hit = puncher.held(player) ? puncher.attack(player, victim) : targets.hitMelee(player, victim, false, 0);
        if (!hit) return;
        // Hide the particles and icon, as the original short melee recovery did.
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 20, 200, false, false, false));
        player.swingHand(Hand.MAIN_HAND, true);
    }

    private LivingEntity trace(ServerPlayerEntity player) {
        var world = player.getWorld();
        var point = player.getEyePos();
        var step = FunctionLaserEffects.forward(player.getYaw(), player.getPitch()).multiply(STEP_LENGTH);
        for (int index = 0; index < STEPS; index++, point = point.add(step)) {
            var probe = point;
            var lower = new Box(probe.add(-0.1875, -1, -0.1875), probe.add(0.8125, 0, 0.8125));
            var upper = new Box(probe.add(-0.8125, 0, -0.8125), probe.add(0.1875, 1, 0.1875));
            List<LivingEntity> contacts = world.getEntitiesByClass(LivingEntity.class, lower,
                    mob -> targets.hittable(mob) && mob.getBoundingBox().intersects(upper));
            if (!contacts.isEmpty()) {
                return contacts.stream().min(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(probe))).orElseThrow();
            }
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(probe)))) return null;
        }
        return null;
    }
}
