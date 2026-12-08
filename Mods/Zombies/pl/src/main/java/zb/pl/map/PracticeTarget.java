package zb.pl.map;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.NameMarker;
import zb.pl.weapon.GunModule;

/** The waiting room's reusable practice target and its two old labels. */
public final class PracticeTarget {
    private static final Vec3d POSITION = new Vec3d(300.5, 92, 158.5);
    private static final String ENTITY_TAG = "zb.pl.practice";
    private final ServerWorld world;
    private final GunModule guns;
    private ZombieEntity zombie;
    private final List<ArmorStandEntity> labels = new ArrayList<>();

    public PracticeTarget(ServerWorld world, GunModule guns) {
        this.world = world;
        this.guns = guns;
    }

    public void show() {
        if (zombie != null && !zombie.isRemoved()) return;
        hide();
        var entity = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
        if (entity == null) return;
        entity.refreshPositionAndAngles(POSITION.x, POSITION.y, POSITION.z, 0, 0);
        entity.setBodyYaw(0);
        entity.setHeadYaw(0);
        entity.setAiDisabled(true);
        entity.setSilent(true);
        entity.setPersistent();
        entity.setInvulnerable(true);
        entity.addCommandTag(ENTITY_TAG);
        zombie = entity;
        if (!world.spawnEntity(entity)) {
            zombie = null;
            return;
        }
        guns.track(zombie, (shooter, gun, hit) ->
                world.sendEntityDamage(zombie, world.getDamageSources().playerAttack(shooter)));
        guns.gunResistance(zombie, 100);
        label(2, "zb.zombie.name.train.0");
        label(2.5, "zb.zombie.name.train.1");
    }

    public void hide() {
        if (zombie != null) {
            guns.untrack(zombie);
            zombie.discard();
            zombie = null;
        }
        labels.forEach(ArmorStandEntity::discard);
        labels.clear();
    }

    /** Clear entities written by a previous interrupted run when their chunk is loaded. */
    public void onLoad(net.minecraft.entity.Entity entity) {
        if (entity.getCommandTags().contains(ENTITY_TAG) && entity != zombie && !labels.contains(entity)) {
            entity.discard();
        }
    }

    private void label(double height, String key) {
        var label = NameMarker.create(world, POSITION.add(0, height, 0), ENTITY_TAG, Text.translatable(key));
        labels.add(label);
        world.spawnEntity(label);
    }
}
