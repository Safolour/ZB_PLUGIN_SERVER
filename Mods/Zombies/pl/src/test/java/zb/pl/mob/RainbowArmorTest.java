package zb.pl.mob;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RainbowArmorTest {
    @Test
    void slowCycleKeepsEachAuthoredEndpointAndTheBlueResetFrame() {
        assertEquals(0x0001ff, RainbowArmor.slowColor(1));
        assertEquals(0x00ffff, RainbowArmor.slowColor(255));
        assertEquals(0x00fffe, RainbowArmor.slowColor(256));
        assertEquals(0x00ff00, RainbowArmor.slowColor(510));
        assertEquals(0xffff00, RainbowArmor.slowColor(765));
        assertEquals(0xff0000, RainbowArmor.slowColor(1020));
        assertEquals(0xff00ff, RainbowArmor.slowColor(1275));
        assertEquals(0x0000ff, RainbowArmor.slowColor(1530));
        assertEquals(0x0000ff, RainbowArmor.slowColor(1531));
    }

    @Test
    void rapidCycleMovesTwoFramesPerPhaseAndClampsAtEachEndpoint() {
        int[] actual = IntStream.rangeClosed(1, 12).map(RainbowArmor::rapidColor).toArray();
        assertArrayEquals(new int[]{0xffc800, 0xffff00, 0x37ff00, 0x00ff00, 0x00ffc8, 0x00ffff,
                0x0037ff, 0x0000ff, 0xc800ff, 0xff00ff, 0xff0037, 0xff0000}, actual);
    }

    @Test
    void gunnerCycleFollowsTheAuthoredFiveChannelUnitsPerTick() {
        assertEquals(0xff0500, RainbowArmor.gunnerColor(1));
        assertEquals(0xffff00, RainbowArmor.gunnerColor(51));
        assertEquals(0xfaff00, RainbowArmor.gunnerColor(52));
        assertEquals(0x00ff00, RainbowArmor.gunnerColor(102));
        assertEquals(0x00ffff, RainbowArmor.gunnerColor(153));
        assertEquals(0x0000ff, RainbowArmor.gunnerColor(204));
        assertEquals(0xff00ff, RainbowArmor.gunnerColor(255));
        assertEquals(0xff0000, RainbowArmor.gunnerColor(306));
    }
}
