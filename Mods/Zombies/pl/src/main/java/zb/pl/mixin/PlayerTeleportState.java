package zb.pl.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a staged movement distinguish its own correction from a later teleport. */
@Mixin(ServerPlayNetworkHandler.class)
public interface PlayerTeleportState {
    @Accessor("requestedTeleportId") int zb$teleportId();
    @Accessor("requestedTeleportPos") Vec3d zb$teleportDestination();
}
