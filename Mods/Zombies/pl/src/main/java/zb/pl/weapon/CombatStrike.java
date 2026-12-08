package zb.pl.weapon;

import zb.pl.mob.CombatArmor;

/** Damage values seen by enemies, independent of equipped item and input. */
public interface CombatStrike {
    int damageTenths();
    int hitGold();
    int criticalGold();
    boolean isGun();
    default boolean usesRangedContactEffects() { return isGun(); }
    default boolean showsHurtFeedback() { return true; }
    default Gun sourceGun() { return null; }
    default int knockbackPower() {
        Gun gun = sourceGun();
        return gun == null ? 0 : gun.punch();
    }
    default int preArmorBonus() { return 0; }
    default int damagePercent() { return 100; }
    default int extraDamage() { return 0; }
    default String rewardCaption() { return null; }
    default boolean paysOnHit() { return true; }
    default int rewardAfterMultipliers(int reward) { return reward; }
    default boolean usesHeat() { return isGun(); }
    default boolean allowsInstantKill() { return true; }

    /** Resolve a hit on health after any shield or invulnerability checks. Null armor means unarmored. */
    default int healthDamage(CombatArmor armor, int heatPercent, boolean critical, int targetCriticalPercent) {
        int base = damageTenths() + preArmorBonus();
        int armored = armor == null ? base : armor.reduce(base);
        int percent = usesHeat() ? scale(damagePercent(), heatPercent) : damagePercent();
        int damage = scale(armored, percent);
        if (critical) damage = scale(scale(damage, targetCriticalPercent), 125);
        return damage + extraDamage();
    }

    default int healthDamage(int heatPercent, boolean critical, int targetCriticalPercent) {
        return healthDamage(null, heatPercent, critical, targetCriticalPercent);
    }

    private static int scale(int value, int percent) {
        return (int) Math.floorDiv((long) value * percent, 100);
    }

    /** Match-wide player damage scale applied after the authored strike's armor, heat and perks. */
    record Scaled(CombatStrike original, int percent) implements CombatStrike {
        public int damageTenths() { return scale(original.damageTenths(), percent); }
        public int hitGold() { return original.hitGold(); }
        public int criticalGold() { return original.criticalGold(); }
        public boolean isGun() { return original.isGun(); }
        public boolean usesRangedContactEffects() { return original.usesRangedContactEffects(); }
        public boolean showsHurtFeedback() { return original.showsHurtFeedback(); }
        public Gun sourceGun() { return original.sourceGun(); }
        public int knockbackPower() { return original.knockbackPower(); }
        public int preArmorBonus() { return scale(original.preArmorBonus(), percent); }
        public int damagePercent() { return original.damagePercent(); }
        public int extraDamage() { return scale(original.extraDamage(), percent); }
        public String rewardCaption() { return original.rewardCaption(); }
        public boolean paysOnHit() { return original.paysOnHit(); }
        public int rewardAfterMultipliers(int reward) { return original.rewardAfterMultipliers(reward); }
        public boolean usesHeat() { return original.usesHeat(); }
        public boolean allowsInstantKill() { return original.allowsInstantKill(); }
        public int healthDamage(CombatArmor armor, int heat, boolean critical, int criticalPercent) {
            return scale(original.healthDamage(armor, heat, critical, criticalPercent), percent);
        }
    }

    record ModifiedGun(int damageTenths, int hitGold, int criticalGold, boolean isGun, String rewardCaption,
                       Gun sourceGun, int damagePercent) implements CombatStrike {
        public ModifiedGun(Gun gun, int damage) { this(gun, damage, 100); }
        public ModifiedGun(Gun gun, int damage, int percent) {
            this(damage, gun.hitGold(), gun.criticalGold(), true, null, gun, percent);
        }
        public ModifiedGun(int damage, int gold, int criticalGold, boolean isGun, String rewardCaption) {
            this(damage, gold, criticalGold, isGun, rewardCaption, null, 100);
        }
    }

    /** Health loss with no equipment multiplier, hit reward, critical or accuracy event. */
    record Bonus(int extraDamage, boolean showsHurtFeedback) implements CombatStrike {
        public Bonus(int extraDamage) { this(extraDamage, true); }
        public int damageTenths() { return 0; }
        public int hitGold() { return 0; }
        public int criticalGold() { return 0; }
        public boolean isGun() { return false; }
        public boolean paysOnHit() { return false; }
        public boolean allowsInstantKill() { return false; }
    }

    /** Area skills apply normal skill damage, with the payment settled by the cast. */
    record BatchSkill(int damageTenths, int hitGold) implements CombatStrike {
        public int criticalGold() { return hitGold; }
        public boolean isGun() { return false; }
        public boolean paysOnHit() { return false; }
        public boolean usesHeat() { return true; }
        public boolean usesRangedContactEffects() { return true; }
    }

    record Skill(int damageTenths, int hitGold, String rewardCaption) implements CombatStrike {
        public Skill(int damageTenths, int hitGold) { this(damageTenths, hitGold, null); }
        public int criticalGold() { return hitGold; }
        public boolean isGun() { return false; }
    }
}
