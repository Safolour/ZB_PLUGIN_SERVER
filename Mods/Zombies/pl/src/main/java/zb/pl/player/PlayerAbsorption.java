package zb.pl.player;

import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Reads and changes gold health through the player's real absorption attribute. */
public final class PlayerAbsorption {
    private static final Identifier BONUS_CAP = Identifier.of("zb_pl", "absorption_cap");
    private static final int DEFAULT_CAP = 200;

    private PlayerAbsorption() { }

    public static float amount(ServerPlayerEntity player) {
        return Math.min((float) player.getAttributeValue(EntityAttributes.MAX_ABSORPTION), player.getAbsorptionAmount());
    }

    public static void add(ServerPlayerEntity player, float points) {
        var cap = player.getAttributeInstance(EntityAttributes.MAX_ABSORPTION);
        if (cap == null || points <= 0) return;
        if (cap.getValue() <= 0 && !cap.hasModifier(BONUS_CAP)) {
            cap.addTemporaryModifier(new EntityAttributeModifier(BONUS_CAP, DEFAULT_CAP, EntityAttributeModifier.Operation.ADD_VALUE));
        }
        float proposed = amount(player) + points;
        player.setAbsorptionAmount(Math.min((float) cap.getValue(), proposed));
    }

    public static float absorb(ServerPlayerEntity player, float damage) {
        float current = amount(player);
        float absorbed = Math.min(current, damage);
        set(player, current - absorbed);
        return damage - absorbed;
    }

    public static int hundredths(ServerPlayerEntity player) {
        return (int) (Math.min(player.getAttributeValue(EntityAttributes.MAX_ABSORPTION), player.getAbsorptionAmount()) * 100);
    }

    public static void spendAtHundredths(ServerPlayerEntity player, int available, int spentTenths) {
        spendHundredths(player, available, spentTenths * 10);
    }

    private static void spendHundredths(ServerPlayerEntity player, int available, int spent) {
        double maximum = player.getAttributeValue(EntityAttributes.MAX_ABSORPTION);
        int desired = Math.max(0, available - spent);
        // Match the amount the old temporary cap produced when it clamped the vanilla float.
        double cap = maximum + (desired - (int) (maximum * 100)) * 0.01;
        set(player, (float) Math.clamp(cap, 0, player.getAbsorptionAmount()));
    }

    /** Spend only gold health using the authored hundredths and cap rounding. */
    public static boolean spendGoldHundredths(ServerPlayerEntity player, int cost) {
        int available = hundredths(player);
        if (available <= 0 || cost <= 0) return false;
        if (available <= cost) clear(player);
        else spendHundredths(player, available, cost);
        return true;
    }

    public static void decay(ServerPlayerEntity player) {
        set(player, Math.max(0, amount(player) - 1));
    }

    public static void limit(ServerPlayerEntity player, float cap) {
        if (amount(player) > cap) set(player, cap);
    }

    public static void clear(ServerPlayerEntity player) { set(player, 0); }

    private static void set(ServerPlayerEntity player, float remaining) {
        player.setAbsorptionAmount(remaining);
        if (remaining != 0) return;
        var cap = player.getAttributeInstance(EntityAttributes.MAX_ABSORPTION);
        if (cap != null) cap.removeModifier(BONUS_CAP);
    }
}
