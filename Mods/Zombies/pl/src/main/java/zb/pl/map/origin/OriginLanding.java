package zb.pl.map.origin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** The Origin's foot-level ring appears only on a landing sampled on consecutive ticks. */
final class OriginLanding {
    private static final int SECTORS = 25;
    private static final List<Vec3d> DIRECTIONS = IntStream.rangeClosed(0, SECTORS).mapToObj(index -> {
        double angle = index * (2 * Math.PI / SECTORS);
        return new Vec3d(Math.round(-100 * Math.sin(angle)) / 100.0, 0,
                Math.round(-100 * Math.cos(angle)) / 100.0);
    }).toList();

    private final ServerWorld world;
    private final Map<UUID, Long> airborne = new HashMap<>();

    OriginLanding(ServerWorld world) { this.world = world; }

    void sample(Vec3d center, List<ServerPlayerEntity> active) {
        long now = world.getTime();
        airborne.values().removeIf(last -> last < now - 1);
        for (var player : active) {
            if (player.squaredDistanceTo(center) > 48 * 48) continue;
            UUID id = player.getUuid();
            if (!player.isOnGround()) {
                airborne.put(id, now);
                continue;
            }
            Long previous = airborne.remove(id);
            if (previous != null && previous == now - 1) {
                PlParticles.otherDirections(world, ParticleTypes.END_ROD, player.getPos(), 40, DIRECTIONS, 0.1);
            }
        }
    }

    void clear() { airborne.clear(); }
}
