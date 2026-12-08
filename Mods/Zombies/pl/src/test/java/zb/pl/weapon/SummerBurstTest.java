package zb.pl.weapon;

import zb.pl.weapon.SummerBurst;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SummerBurstTest {
    @Test
    void capsPelletsAndConservesDamageInWholePoints() {
        var pellets = SummerBurst.damage(61, 30);
        assertEquals(60, pellets.length);
        assertEquals(1_830, Arrays.stream(pellets).sum());
        assertArrayEquals(new int[]{40, 40, 40, 30}, Arrays.copyOf(pellets, 4));
    }

    @Test
    void sendsFractionOnTheFirstPelletOnly() {
        assertArrayEquals(new int[]{24, 20, 10}, SummerBurst.damage(3, 18));
        assertArrayEquals(new int[0], SummerBurst.damage(0, 30));
    }
}
