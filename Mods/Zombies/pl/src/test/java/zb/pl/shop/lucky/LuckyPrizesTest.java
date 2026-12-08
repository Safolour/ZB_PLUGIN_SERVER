package zb.pl.shop.lucky;

import java.time.Month;
import java.util.List;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;
import zb.pl.weapon.Gun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class LuckyPrizesTest {
    private final LuckyPrizes pool = LuckyPrizes.load(LuckyPrizes.class, "/zb_pl/lucky_pool.json");

    @Test void allFourSeasonsUseTheEquippedGunModelInTheRoll() {
        for (var month : List.of(Month.MARCH, Month.JUNE, Month.SEPTEMBER, Month.DECEMBER)) {
            var seasonal = pool.available(1, month).stream().filter(prize -> prize.id().startsWith("season_")).toList();
            assertEquals(1, seasonal.size(), month.toString());
            var prize = seasonal.getFirst();
            var gun = Gun.named(prize.id());
            assertNotNull(gun);
            assertEquals(gun.itemModel(), prize.itemModel(), prize.id());
            assertEquals(gun.itemModel(), Identifier.of(prize.model()), prize.id());
        }
    }
}
