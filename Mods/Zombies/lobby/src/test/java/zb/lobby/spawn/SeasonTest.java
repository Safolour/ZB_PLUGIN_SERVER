package zb.lobby.spawn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Month;
import org.junit.jupiter.api.Test;

class SeasonTest {
    @Test
    void allMonthsUseFzbSeasonBoundaries() {
        Season[] expected = {
                Season.WINTER, Season.WINTER, Season.SPRING, Season.SPRING, Season.SPRING, Season.SUMMER,
                Season.SUMMER, Season.SUMMER, Season.AUTUMN, Season.AUTUMN, Season.AUTUMN, Season.WINTER
        };
        for (Month month : Month.values()) {
            assertEquals(expected[month.getValue() - 1], Season.fromMonth(month), month::name);
        }
    }

    @Test
    void spawnPointsKeepOriginalCoordinatesAndFacing() {
        assertEquals(new Season.SpawnPoint(161, 101, 660, 0, 0), Season.SPRING.spawnPoint());
        assertEquals(new Season.SpawnPoint(482, 101, 660, 0, 0), Season.SUMMER.spawnPoint());
        assertEquals(new Season.SpawnPoint(803, 101, 646, 0, 0), Season.AUTUMN.spawnPoint());
        assertEquals(new Season.SpawnPoint(1113, 101, 671, -135, 0), Season.WINTER.spawnPoint());
    }
}
