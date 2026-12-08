package zb.pl.weapon;

import zb.pl.weapon.CombatStrike;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import zb.pl.presentation.ActorVisibility;
import zb.pl.presentation.CombatFeedback;

/** One lightning impact, shared by the rod and the bullet perk. */
public final class LightningStrike {
    private static final int GOLD = 50;
    private static final CombatStrike DAMAGE = new CombatStrike.BatchSkill(800, GOLD);
    private final GunModule guns;
    private final MatchEconomy economy;
    private final IntUnaryOperator rewardMultiplier;
    private final Predicate<LivingEntity> mechanism;

    public LightningStrike(GunModule guns, MatchEconomy economy, IntUnaryOperator rewardMultiplier, Predicate<LivingEntity> mechanism) {
        this.guns = guns;
        this.economy = economy;
        this.rewardMultiplier = rewardMultiplier;
        this.mechanism = mechanism;
    }

    void fromRod(ServerPlayerEntity player, LivingEntity target) {
        var name = ActorVisibility.combatName(target);
        var impact = strike(player, target.getPos());
        var skill = Text.translatable("zb.item.skill.tellraw.lightningrod.0");
        if (impact.enemies == 1) {
            player.sendMessage(Text.translatable("zb.item.skill.lightningrod.tellraw.0", name, skill), false);
        } else if (impact.enemies > 1) {
            var count = Text.literal(Integer.toString(impact.enemies)).formatted(Formatting.YELLOW);
            player.sendMessage(Text.translatable("zb.item.skill.lightningrod.tellraw.1", count, skill), false);
        }
        if (impact.rays == 0 || impact.enemies > 0) reward(player, "zb.item.skill.tellraw.lightningrod.2");
    }

    public void fromPerk(ServerPlayerEntity player, Vec3d center) {
        if (strike(player, center).enemies > 0) reward(player, "zb.item.perk.lightning_bullet.gold");
    }

    private Impact strike(ServerPlayerEntity player, Vec3d center) {
        var world = player.getWorld();
        int enemies = 0;
        int rays = 0;
        for (var target : guns.targets(world, center, 5)) {
            if (!guns.hit(player, target, DAMAGE)) continue;
            if (mechanism.test(target)) rays++;
            else enemies++;
        }
        var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (bolt != null) {
            bolt.setPosition(center);
            bolt.setCosmetic(true);
            world.spawnEntity(bolt);
        }
        return new Impact(enemies, rays);
    }

    private void reward(ServerPlayerEntity player, String key) {
        CombatFeedback.reward(economy, player, rewardMultiplier.applyAsInt(GOLD), key);
    }

    private record Impact(int enemies, int rays) {}
}
