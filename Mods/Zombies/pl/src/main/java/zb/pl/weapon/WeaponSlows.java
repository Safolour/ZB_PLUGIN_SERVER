package zb.pl.weapon;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.Identifier;

/** Distinct timed weapon slows stack using the movement attribute, without replacing vanilla effects. */
public final class WeaponSlows {
    public enum Kind {
        PARALLAX("parallax", 1, 0.25), SNOWBALL("snowball", 99, 0.25), ULTIMATE_SNOWBALL("ultimate_snowball", 119, 0.35),
        FROZEN_BULLET("frozen_bullet", 39, 0.25);

        final int ticks;
        final EntityAttributeModifier modifier;

        Kind(String id, int ticks, double fraction) {
            this.ticks = ticks;
            modifier = new EntityAttributeModifier(Identifier.of("zb_pl", id + "_slow"), -fraction,
                    EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }

    private record Slow(LivingEntity target, Kind kind) {
        void remove() {
            var speed = target.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(kind.modifier.id());
        }
    }

    private final Map<Slow, Long> expiry = new HashMap<>();

    public void apply(LivingEntity target, Kind kind) {
        if (target.getCommandTags().contains("cantslow")) return;
        var speed = target.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (!speed.hasModifier(kind.modifier.id())) speed.addTemporaryModifier(kind.modifier);
        expiry.put(new Slow(target, kind), target.getWorld().getTime() + kind.ticks);
    }

    public void tick() {
        expiry.entrySet().removeIf(entry -> {
            var slow = entry.getKey();
            if (slow.target().isAlive() && slow.target().getWorld().getTime() < entry.getValue()) return false;
            slow.remove();
            return true;
        });
    }

    public void clear() {
        expiry.keySet().forEach(Slow::remove);
        expiry.clear();
    }
}
