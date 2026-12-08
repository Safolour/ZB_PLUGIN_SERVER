package zb.pl.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class CombatArmorTest {
    @Test void ordinaryCutsUseSpawnArmorAndStopAtHalf() {
        var armor = new CombatArmor(75);
        armor.cut();
        assertEquals(25, armor.reduce(100));
        armor.cut();
        assertEquals(26, armor.reduce(100));
        for (int step = 0; step < 80; step++) armor.cut();
        assertEquals(63, armor.reduce(100));
    }

    @Test void originRepairAndCutsKeepIndependentFractionsAtTheFloor() {
        var armor = new CombatArmor(80, CombatArmor.CutProfile.REINFORCED);
        for (int step = 0; step < 100; step++) armor.cut();
        assertEquals(4000, armor.reduce(10000));
        armor.repair(5);
        assertEquals(3995, armor.reduce(10000));
        armor.repair(95);
        assertEquals(3900, armor.reduce(10000));
        for (int step = 0; step < 2; step++) armor.cut();
        assertEquals(3900, armor.reduce(10000));
        armor.cut();
        assertEquals(4000, armor.reduce(10000));
        armor.repair(5005);
        assertEquals(0, armor.reduce(10000));
        for (int step = 0; step < 3; step++) armor.cut();
        assertEquals(100, armor.reduce(10000));
    }
}
