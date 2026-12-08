package zb.pl.presentation;

import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.MarkerArmorStand;

/** The old invisible armor stand anchor for a floating label or downed player's seat. */
public final class NameMarker {
    private NameMarker() {}

    public static ArmorStandEntity create(ServerWorld world, Vec3d position, String tag, Text name) {
        return create(world, position, tag, name, true);
    }

    public static ArmorStandEntity create(ServerWorld world, Vec3d position, String tag, Text name, boolean small) {
        var marker = new ArmorStandEntity(world, position.x, position.y, position.z);
        var stand = (MarkerArmorStand) marker;
        stand.zb$setMarker(true);
        stand.zb$setSmall(small);
        marker.setInvisible(true);
        marker.setNoGravity(true);
        marker.setInvulnerable(true);
        marker.addCommandTag(tag);
        if (name != null) {
            marker.setCustomName(name);
            marker.setCustomNameVisible(true);
        }
        return marker;
    }
}
