package zb.pl.weapon;

import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import zb.pl.perk.GoldThrower;

/** Hooks supplied by a map or a game mode to the shared weapon engine. */
public interface WeaponPerks {
    enum Kind { DOUBLE_AMMO, QUICK_FIRE, GOLD_THROWER, LIGHTNING_BULLET, FAST_REGENERATION, GRAVITY_BULLET }

    default boolean has(ServerPlayerEntity player, Kind kind) { return false; }
    default GoldThrower goldThrower() { return null; }
    default boolean hasScheduledDrop(LivingEntity target) { return false; }
    default CombatStrike modify(ServerPlayerEntity player, CombatStrike attack, LivingEntity target, GoldThrower.Shot shot) { return attack; }
    default int knockback(ServerPlayerEntity player, int power, boolean canReverse) { return power; }
    default boolean magnetic(ServerPlayerEntity player) { return false; }
    default void afterHit(ServerPlayerEntity player, LivingEntity target, CombatStrike attack, GoldThrower.Shot shot, boolean scheduledDrop) {}
    default void shooting(ServerPlayerEntity player, Gun gun) {}
    default void finishShooting() {}
}
