package zb.pl.economy;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchEconomyTest {
    @Test
    void failedPurchaseAndReconnectPreserveBalances() {
        var economy = new MatchEconomy();
        var player = UUID.randomUUID();
        var spectator = UUID.randomUUID();
        economy.open(player);
        assertEquals(15, economy.award(player, 15));
        assertFalse(economy.spend(player, 16));
        assertTrue(economy.spend(player, 10));
        economy.open(player);
        assertEquals(5, economy.balance(player));
        assertThrows(IllegalArgumentException.class, () -> economy.award(spectator, 15));
        assertThrows(IllegalArgumentException.class, () -> economy.spend(player, -1));
    }
}
