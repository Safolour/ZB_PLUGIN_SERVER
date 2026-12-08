package zb.pl.shop.lucky;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import zb.pl.economy.MatchEconomy;
import zb.pl.shop.lucky.LuckyPrizes.Prize;

/** A paid reservation is unlocked by standard draws and consumed by the next standard draw. */
public final class LuckyGuarantee {
    public enum Selection { ACCEPTED, NOT_AVAILABLE, INSUFFICIENT_FUNDS }

    private final MatchEconomy economy;
    private final int requiredDraws, price;
    private final Map<UUID, Player> state = new HashMap<>();

    LuckyGuarantee(MatchEconomy economy, int requiredDraws, int price) {
        this.economy = economy;
        this.requiredDraws = requiredDraws;
        this.price = price;
    }

    public int price() { return price; }

    public boolean canReserve(UUID id) {
        var player = state.get(id);
        return player != null && player.draws >= requiredDraws && player.selected == null;
    }

    public Prize reserved(UUID id) {
        var player = state.get(id);
        return player == null ? null : player.selected;
    }

    Selection choose(UUID id, Prize prize, List<Prize> available, boolean change) {
        var player = state.get(id);
        if (player == null || player.draws < requiredDraws || change != (player.selected != null) || !available.contains(prize)) {
            return Selection.NOT_AVAILABLE;
        }
        if (!change && !economy.spend(id, price)) return Selection.INSUFFICIENT_FUNDS;
        player.selected = prize;
        return Selection.ACCEPTED;
    }

    public boolean cancel(UUID id) {
        var player = state.get(id);
        if (player == null || player.selected == null) return false;
        player.selected = null;
        economy.award(id, price);
        return true;
    }

    Prize draw(UUID id, boolean discounted) {
        if (discounted) return null;
        var player = state.computeIfAbsent(id, ignored -> new Player());
        Prize selected = player.selected;
        if (selected == null) player.draws = Math.min(requiredDraws, player.draws + 1);
        else {
            player.draws = 0;
            player.selected = null;
        }
        return selected;
    }

    void reset() { state.clear(); }

    private static final class Player {
        int draws;
        Prize selected;
    }
}
