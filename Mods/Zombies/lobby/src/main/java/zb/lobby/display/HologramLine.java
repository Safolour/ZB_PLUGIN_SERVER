package zb.lobby.display;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ErrorReporter;

/** One line of the original floating nameplate layout. */
public final class HologramLine extends ArmorStandEntity {
    public HologramLine(ServerWorld world, double x, double y, double z, Text text) {
        super(EntityType.ARMOR_STAND, world);
        var flags = NbtWriteView.create(ErrorReporter.EMPTY, world.getRegistryManager());
        flags.putBoolean("Small", true);
        flags.putBoolean("Marker", true);
        flags.putBoolean("Invisible", true);
        flags.putBoolean("NoGravity", true);
        readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), flags.getNbt()));
        refreshPositionAndAngles(x, y, z, 0, 0);
        setCustomName(text);
        setCustomNameVisible(true);
    }

    @Override
    public boolean shouldSave() { return false; }
}
