package zb.pl.player;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import zb.pl.equipment.ArmorGrade;

/** Authored skills use tenth-heart-point integers before absorption and downing. */
public final class SkillDamage {
    private SkillDamage() {}

    @FunctionalInterface
    public interface Sink {
        void hit(ServerPlayerEntity player, int tenths, Text cause);
    }

    public static int afterDefenses(int raw, ArmorGrade grade, boolean guarding, int perkDefense, int incomingPercent) {
        return afterDefenses(raw, grade.armor(), grade.toughness(), guarding, perkDefense, incomingPercent);
    }

    static int afterDefenses(int raw, int armor, int toughness, boolean guarding, int perkDefense, int incomingPercent) {
        // Each original scoreboard division truncates before the next operation.
        long reduction = Math.min(400, Math.max(4L * armor, 20L * armor - 8L * raw / (8 + toughness)));
        long damage = raw * (500 - reduction) / 500;
        if (guarding) damage /= 2;
        damage = damage * (100 - perkDefense) / 100;
        return (int) Math.clamp(damage * incomingPercent / 100, 0, Integer.MAX_VALUE);
    }

    record Debit(boolean down, int goldTenths, int redTenths) {}

    static Debit debit(float health, int goldHundredths, int damageTenths) {
        int gold = goldHundredths / 10;
        if (damageTenths >= (long) (health * 10.0) + gold) return new Debit(true, 0, 0);
        int absorbed = Math.min(damageTenths, gold);
        return new Debit(false, absorbed, damageTenths - absorbed);
    }

    /** Applies a previously calculated loss. True means the caller must enter the downed flow. */
    public static boolean debit(ServerPlayerEntity player, int damageTenths) {
        if (damageTenths <= 0) return false;
        int gold = PlayerAbsorption.hundredths(player);
        var result = debit(player.getHealth(), gold, damageTenths);
        if (result.down) return true;
        if (result.goldTenths != 0) PlayerAbsorption.spendAtHundredths(player, gold, result.goldTenths);
        if (result.redTenths != 0) {
            double before = Math.floor(player.getHealth() * 100_000.0) / 100_000.0;
            player.setHealth((float) Math.max(1.0, before - (result.redTenths * 0.1f)));
        }
        return false;
    }
}
