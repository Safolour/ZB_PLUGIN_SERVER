package zb.pl.economy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Gold balances scoped to the match. Call from the server thread. */
public final class MatchEconomy {
    private final Map<UUID, Integer> balances = new HashMap<>();

    public void clear() { balances.clear(); }

    public void open(UUID player) { balances.putIfAbsent(player, 0); }

    public boolean hasAccount(UUID player) { return balances.containsKey(player); }

    public int balance(UUID player) { return balances.getOrDefault(player, 0); }

    public int award(UUID player, int amount) {
        validateAmount(amount);
        int updated = Math.addExact(account(player), amount);
        balances.put(player, updated);
        return updated;
    }

    public int hitReward(UUID player, int amount) {
        int updated = Math.addExact(account(player), amount);
        balances.put(player, updated);
        return updated;
    }

    public boolean spend(UUID player, int amount) {
        validateAmount(amount);
        int existing = account(player);
        if (existing < amount) return false;
        balances.put(player, existing - amount);
        return true;
    }

    private int account(UUID player) {
        Integer balance = balances.get(player);
        if (balance == null) throw new IllegalArgumentException("Player has no account in this match: " + player);
        return balance;
    }

    private static void validateAmount(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Gold amount cannot be negative");
    }
}
