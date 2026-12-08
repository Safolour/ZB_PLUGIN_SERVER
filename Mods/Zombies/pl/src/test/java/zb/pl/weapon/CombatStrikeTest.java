package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import zb.pl.mob.CombatArmor;

class CombatStrikeTest {
    @Test void armorHeatAndEachCriticalMultiplierRoundAtTheirOwnStep() {
        var strike = new Hit(0, 100, 0);
        var armor = new CombatArmor(20);
        assertEquals(48, strike.healthDamage(armor, 100, false, 150));
        assertEquals(90, strike.healthDamage(armor, 100, true, 150));
        assertEquals(61, strike.healthDamage(armor, 70, true, 150));
        assertEquals(35, strike.healthDamage(armor, 40, true, 150));
    }

    @Test void missingHealthAddsToBaseAndPerkPercentCombinesWithHeat() {
        var armor = new CombatArmor(20);
        assertEquals(135, new Hit(30, 100, 0).healthDamage(armor, 100, true, 150));
        assertEquals(102, new Hit(0, 167, 0).healthDamage(armor, 70, true, 150));
        assertEquals(127, new Hit(30, 137, 0).healthDamage(armor, 70, true, 150));
    }

    @Test void fractionalOriginArmorPrecedesTheGlobalCriticalMultiplier() {
        var armor = new CombatArmor(80, CombatArmor.CutProfile.REINFORCED);
        armor.repair(5);
        assertEquals(13, new Hit(0, 100, 0).healthDamage(armor, 100, true, 100));
    }

    @Test void bonusDamageBypassesArmorHeatAndCritical() {
        var armor = new CombatArmor(100);
        assertEquals(5, new Hit(30, 167, 5).healthDamage(armor, 40, true, 150));
        assertEquals(500, new CombatStrike.Bonus(500).healthDamage(armor, 40, false, 150));
        assertEquals(60, new CombatStrike.Skill(60, 10).healthDamage(40, false, 100));
        assertEquals(24, new CombatStrike.BatchSkill(60, 10).healthDamage(40, false, 100));
    }

    private record Hit(int preArmorBonus, int damagePercent, int extraDamage) implements CombatStrike {
        public int damageTenths() { return 60; }
        public int hitGold() { return 10; }
        public int criticalGold() { return 15; }
        public boolean isGun() { return true; }
    }
}
