package zb.pl.presentation;

import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.economy.MatchEconomy;
import zb.pl.weapon.CombatStrike;

/** The shot's local hit cue and original gold message are independent of world damage animation. */
public final class CombatFeedback {
    private CombatFeedback() { }

    public static void hurt(ServerWorld world, LivingEntity target, ServerPlayerEntity attacker, CombatStrike hit) {
        if (attacker != null && (hit == null || hit.showsHurtFeedback())) {
            world.sendEntityDamage(target, world.getDamageSources().playerAttack(attacker));
        }
    }

    public static void gunHit(ServerPlayerEntity player, boolean critical) {
        player.playSoundToPlayer(SoundEvents.ENTITY_ARROW_HIT_PLAYER, SoundCategory.RECORDS, 1, critical ? 1.5f : 2);
    }

    public static void reward(MatchEconomy economy, ServerPlayerEntity player, int gold, boolean critical) {
        String suffix = critical ? "zb.item.gold.crit_hit" : null;
        reward(economy, player, gold, suffix);
    }

    public static void reward(MatchEconomy economy, ServerPlayerEntity player, int gold, boolean critical, CombatStrike hit) {
        if (player == null || hit != null && !hit.paysOnHit()) return;
        if (hit != null) gold = hit.rewardAfterMultipliers(gold);
        String suffix = hit == null ? null : hit.rewardCaption();
        if (suffix == null && critical) suffix = "zb.item.gold.crit_hit";
        reward(economy, player, gold, suffix);
    }

    public static void reward(MatchEconomy economy, ServerPlayerEntity player, int gold, String suffix) {
        if (gold == 0) return;
        economy.hitReward(player.getUuid(), gold);
        showReward(player, gold, suffix);
    }

    public static void showReward(ServerPlayerEntity player, int gold, String suffix) {
        var number = Text.literal(Integer.toString(gold)).formatted(Formatting.GOLD);
        var line = Text.translatable(gold > 0 ? "zb.item.gold" : "zb.item.gold0", number);
        if (gold > 0 && suffix != null) line.append(Text.translatable(suffix));
        player.sendMessage(line, false);
    }
}
