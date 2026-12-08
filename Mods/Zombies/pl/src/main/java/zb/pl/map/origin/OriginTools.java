package zb.pl.map.origin;

import java.util.List;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** Five-shovel volleys, homing pickaxes, three falling sword strikes with lifecycle routing for the Origin beam. */
final class OriginTools {
    private final ServerWorld world;
    private final OriginSwords swords;
    final OriginLaser laser;
    private final OriginShovels shovels;
    private final OriginPickaxes pickaxes;
    private int volleyAge = -1;
    private ItemStack hand = ItemStack.EMPTY;

    OriginTools(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        swords = new OriginSwords(world, effects, damage);
        laser = new OriginLaser(world, effects, damage);
        shovels = new OriginShovels(world, effects, damage);
        pickaxes = new OriginPickaxes(world, effects, damage);
    }

    boolean volleying() { return volleyAge >= 0; }
    boolean pickaxeCapacity() { return pickaxes.canLaunch(); }

    boolean volley(OriginFighter boss, List<ServerPlayerEntity> active) {
        if (OriginTargeting.nearest(active, boss.body.getPos(), 80) == null) return false;
        volleyAge = 0;
        hand = boss.body.getMainHandStack().copy();
        boss.body.equipStack(EquipmentSlot.MAINHAND, Items.DIAMOND_PICKAXE.getDefaultStack());
        var at = boss.body.getPos();
        PlParticles.otherLevelsWithin(world, ParticleTypes.FIREWORK, at, at.add(0, 1.8, 0), 80,
                5, 5, 0, 0, 0, 0.1);
        shovels.launch(boss, active);
        return true;
    }

    boolean sword(OriginFighter boss, List<ServerPlayerEntity> active) { return swords.start(boss, active); }

    void tickProjectiles(List<ServerPlayerEntity> active) {
        swords.tick(active);
        shovels.tick(active);
        pickaxes.tick(active);
        laser.tickModels();
    }

    void tickVolley(OriginFighter boss, List<ServerPlayerEntity> active) {
        if (!volleying()) return;
        if (OriginTargeting.nearest(active, boss.body.getPos(), 80) == null) {
            endVolley(boss);
            return;
        }
        ++volleyAge;
        if (volleyAge == 5 || volleyAge == 10 || volleyAge == 15 || volleyAge == 16) shovels.launch(boss, active);
        if (volleyAge % 4 == 2 && volleyAge <= 18) {
            for (var player : active) {
                if (player.squaredDistanceTo(boss.body) > 1024) continue;
                var at = player.getPos();
                PlParticles.otherLevelsWithin(world, ParticleTypes.FIREWORK, at, at.add(0, 1.1, 0), 80,
                        1, 1, 0.16, 0.27, 0.16, 0.015);
            }
        }
        if (volleyAge == 20 || (volleyAge == 19 && pickaxes.launch(boss, active))) endVolley(boss);
    }

    void endVolley(OriginFighter boss) {
        if (volleying()) boss.body.equipStack(EquipmentSlot.MAINHAND, hand);
        hand = ItemStack.EMPTY;
        volleyAge = -1;
    }

    void clear(OriginFighter boss) {
        endVolley(boss);
        laser.clear(boss);
        shovels.clear();
        pickaxes.clear();
        swords.clear();
    }
}
