package zb.pl.map.guardian;

import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Radial and vertical checks for the two guardian ring attacks. */
record GuardianRingBand(double inner, double outer) {
    boolean contains(Vec3d source, Vec3d player) {
        double squared = source.squaredDistanceTo(player);
        return squared >= inner * inner && squared <= outer * outer;
    }

    ServerPlayerEntity firstAtHeight(Vec3d origin, List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (!contains(origin, player.getPos())) continue;
            // The old height check consumed its marker on the first candidate in the band.
            return Math.abs(player.getY() - origin.y) <= 1 ? player : null;
        }
        return null;
    }
}
