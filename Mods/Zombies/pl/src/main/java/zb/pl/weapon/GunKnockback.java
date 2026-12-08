package zb.pl.weapon;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** A gun hit replaces the target's queued motion before the next world update. */
public final class GunKnockback {
    private static final double VELOCITY_SCALE = 0.00000025;
    private final Map<LivingEntity, Integer> authoredResistance = new HashMap<>();
    private final Map<LivingEntity, Vec3d> pending = new HashMap<>();

    public void setResistance(LivingEntity target, int percent) {
        authoredResistance.put(target, percent);
        if (percent == 100) cancel(target);
    }

    public void strike(LivingEntity target, Vec3d source, int force) {
        strike(target, target.getPos(), source, force);
    }

    public void strike(LivingEntity target, Vec3d origin, Vec3d source, int force) {
        queue(target, origin, source, force, resistance(target));
    }

    public void strikePuncher(LivingEntity target, Vec3d source, int force) {
        if (!target.getCommandTags().contains("cantpuncher")) queue(target, target.getPos(), source, force, 0);
    }

    public void strikeParallax(LivingEntity target, Vec3d source, int force, boolean boss) {
        // Explicitly anchored map actors and attached hitboxes keep their authored immunity.
        boolean anchored = authoredResistance.getOrDefault(target, 0) == 100 || target.getCommandTags().contains("cantpuncher");
        queue(target, target.getPos(), source, force, boss || anchored ? resistance(target) : 0);
    }

    private void queue(LivingEntity target, Vec3d origin, Vec3d source, int force, int resistance) {
        var motion = velocity(origin, source, force, resistance);
        if (motion.equals(Vec3d.ZERO)) pending.remove(target);
        else pending.put(target, motion);
    }

    private int resistance(LivingEntity target) {
        var authored = authoredResistance.get(target);
        if (authored != null) return authored;
        if (target.getCommandTags().contains("cantpuncher")) return 100;
        var attribute = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
        return attribute == null ? 0 : (int) Math.round(attribute.getValue() * 100);
    }

    public void tick(ServerWorld world) {
        for (var entry : pending.entrySet()) {
            var target = entry.getKey();
            if (!target.isAlive() || target.getWorld() != world) continue;
            target.setVelocity(entry.getValue());
            target.velocityModified = true;
        }
        pending.clear();
    }

    public void cancel(LivingEntity target) { pending.remove(target); }

    public void remove(LivingEntity target) {
        cancel(target);
        authoredResistance.remove(target);
    }

    public void clearPending() { pending.clear(); }

    public static Vec3d velocity(Vec3d origin, Vec3d source, int force, int resistance) {
        int strength = force * (resistance - 100);
        if (strength == 0) return Vec3d.ZERO;
        var toward = GunRayAim.lookAt(origin, source).forward();
        return new Vec3d(component(toward.x, strength), component(toward.y, strength), component(toward.z, strength));
    }

    private static double component(double coordinate, int strength) {
        return (MathHelper.floor(coordinate * 100) * strength) * VELOCITY_SCALE;
    }
}
