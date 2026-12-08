package zb.pl.perk;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import net.minecraft.server.network.ServerPlayerEntity;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.Gun;

/** The Gold Thrower fee belongs to the launched attack, including its delayed parts. */
public final class GoldThrower {
    private final MatchEconomy economy;
    private final IntUnaryOperator rewardMultiplier;
    private final Predicate<ServerPlayerEntity> enabled;
    private final IntSupplier participants;
    private final Predicate<ServerPlayerEntity> participating;
    private final Set<ServerPlayerEntity> leftClicks = new HashSet<>();

    public GoldThrower(MatchEconomy economy, IntUnaryOperator rewardMultiplier, IntSupplier participants,
                       Predicate<ServerPlayerEntity> participating, Predicate<ServerPlayerEntity> enabled) {
        this.economy = economy;
        this.rewardMultiplier = rewardMultiplier;
        this.enabled = enabled;
        this.participants = participants;
        this.participating = participating;
    }

    public Shot begin(ServerPlayerEntity player, CombatStrike weapon) {
        if (!enabled.test(player) || !ownsAccount(player)) return null;
        return new Shot(player.getUuid(), normalFeeBase(weapon.hitGold()), golden(weapon.sourceGun()));
    }

    public void finish(ServerPlayerEntity player, Shot shot, Volley volley) {
        if (shot == null || !shot.owner.equals(player.getUuid()) || !shot.finishPart() || !ownsAccount(player)) return;
        int numerator = rewardMultiplier.applyAsInt(shot.feeBase) * percent(participants.getAsInt());
        int fee = volley == null ? roundUp(numerator) : volley.add(numerator);
        if (fee == 0) return;
        if (volley == null) CombatFeedback.reward(economy, player, -fee, null);
        else economy.hitReward(shot.owner, -fee);
    }

    public void finishVolley(ServerPlayerEntity player, Volley volley) {
        if (volley.total > 0) CombatFeedback.showReward(player, -volley.total, null);
    }

    public void leftClick(ServerPlayerEntity player) { leftClicks.add(player); }

    public void tick() {
        for (var player : leftClicks) {
            if (enabled.test(player) && ownsAccount(player)) CombatFeedback.reward(economy, player, -1, null);
        }
        leftClicks.clear();
    }

    public void clear() { leftClicks.clear(); }

    private boolean ownsAccount(ServerPlayerEntity player) {
        var uuid = player.getUuid();
        return participating.test(player) && economy.hasAccount(uuid)
                && player.getWorld().getServer().getPlayerManager().getPlayer(uuid) == player;
    }

    static int normalFeeBase(int normalReward) { return Math.max(1, Math.abs(normalReward)); }

    public static int percent(int participants) { return Math.min(90, participants * 10); }

    public static int cutReward(int reward, int percent) {
        return reward <= 0 ? reward : reward - roundUp(reward * percent);
    }

    private static int roundUp(int numerator) { return (numerator + 99) / 100; }

    public static int dropChance(int hits, int shots) { return 75 + 75 * Math.min(hits, shots) / Math.max(1, shots); }

    public static boolean golden(Gun gun) {
        if (gun == null) return false;
        return switch (gun.family()) {
            case FLAMETHROWER, MAGNUM, GOLD_DIGGER, RAINBOW_RIFLE, SUMMER -> true;
            default -> false;
        };
    }

    /** Each part closes once. A hit from any part waives this shot's fee. */
    public static final class Shot {
        private final UUID owner;
        private final int feeBase;
        private final boolean golden;
        private int remaining = 1;
        private boolean hit;

        Shot(UUID owner, int feeBase, boolean golden) {
            this.owner = owner;
            this.feeBase = feeBase;
            this.golden = golden;
        }

        public void hit() { hit = true; }
        public void reserve(int children) { remaining += children; }
        boolean finishPart() { return remaining > 0 && --remaining == 0 && !hit; }
        public boolean golden() { return golden; }
    }

    /** Synchronous pellets share rounding and a single final notice. */
    public static final class Volley {
        private int remainder = 99, total;

        int add(int numerator) {
            int pooled = numerator + remainder;
            remainder = pooled % 100;
            int fee = pooled / 100;
            total += fee;
            return fee;
        }
    }
}
