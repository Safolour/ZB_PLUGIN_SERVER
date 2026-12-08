package zb.lobby.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import zb.lib.settings.PlayerSettings.Particles;

/** Per-viewer routing for cosmetic lobby particles. World blocks and display entities stay shared. */
final class ParticleAudience {
    private final ServerWorld world;
    private final List<Viewer> viewers = new ArrayList<>();
    private int sequence;

    ParticleAudience(ServerWorld world, Function<UUID, Particles> preferences) {
        this.world = world;
        sequence = world.getServer().getTicks() / 2;
        for (ServerPlayerEntity player : world.getPlayers()) {
            Particles detail = preferences.apply(player.getUuid());
            if (detail != Particles.OFF) {
                viewers.add(new Viewer(player, detail));
            }
        }
    }

    boolean hasViewer(Vec3d center, double radius) {
        double squared = radius * radius;
        return viewers.stream().anyMatch(viewer -> viewer.player.squaredDistanceTo(center) <= squared);
    }

    boolean isEmpty() {
        return viewers.isEmpty();
    }

    void spawn(ParticleEffect effect, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        spawn(effect, false, false, x, y, z, count, dx, dy, dz, speed);
    }

    void spawn(ParticleEffect effect, boolean force, boolean important, double x, double y, double z, int count,
               double dx, double dy, double dz, double speed) {
        boolean skipSparse = (sequence++ & 1) == 1;
        for (Viewer viewer : viewers) {
            boolean fewer = viewer.detail == Particles.FEWER;
            if (fewer && count <= 1 && skipSparse && effect != net.minecraft.particle.ParticleTypes.SONIC_BOOM) {
                continue;
            }
            int density = fewer && count > 1 ? (count + 1) / 2 : count;
            world.spawnParticles(viewer.player, effect, force, important, x, y, z, density, dx, dy, dz, speed);
        }
    }

    private record Viewer(ServerPlayerEntity player, Particles detail) {}
}
