package zb.pl.mob;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;

/** Synchronizes authored health directly to the entity attributes used by vanilla and health-bar mods. */
public final class MobHealthView {
    private MobHealthView() { }

    static float maximum(int maximumTenths) { return Math.max(1, maximumTenths / 10f); }

    static float current(int currentTenths, int maximumTenths) {
        // The owning encounter retires the living body when its death sequence is ready.
        return Math.max(0.1f, Math.min(currentTenths, maximumTenths) / 10f);
    }

    public static void sync(LivingEntity body, int currentTenths, int maximumTenths) {
        var attribute = body.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attribute == null || !body.isAlive()) return;
        attribute.setBaseValue(maximum(maximumTenths));
        body.setHealth(current(currentTenths, maximumTenths));
    }
}
