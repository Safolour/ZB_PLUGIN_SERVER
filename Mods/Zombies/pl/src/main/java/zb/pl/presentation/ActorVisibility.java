package zb.pl.presentation;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.text.Text;

/** Maintains invisible living bodies through vanilla status-effect updates. */
public final class ActorVisibility {
    private static final Map<LivingEntity, Text> COMBAT_NAMES = new WeakHashMap<>();

    private ActorVisibility() { }

    public static void setCombatName(LivingEntity actor, Text name) {
        COMBAT_NAMES.put(actor, name);
    }

    /** Keep the authored name server-side. A hidden scoreboard name would also hide NEAT health bars. */
    public static void hideMobName(LivingEntity actor) {
        var authored = actor.getCustomName();
        if (authored == null) return;
        setCombatName(actor, authored);
        actor.setCustomName(null);
        actor.setCustomNameVisible(false);
    }

    public static Text customCombatName(LivingEntity actor) {
        var name = actor.getCustomName();
        return name != null ? name : COMBAT_NAMES.get(actor);
    }

    public static Text combatName(LivingEntity actor) {
        var name = customCombatName(actor);
        return name != null ? name : actor.getName();
    }

    public static void hide(LivingEntity actor) {
        actor.setInvisible(true);
        actor.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY,
                StatusEffectInstance.INFINITE, 0, false, false, false));
    }

    public static void reveal(LivingEntity actor) {
        actor.removeStatusEffect(StatusEffects.INVISIBILITY);
        actor.setInvisible(false);
    }
}
