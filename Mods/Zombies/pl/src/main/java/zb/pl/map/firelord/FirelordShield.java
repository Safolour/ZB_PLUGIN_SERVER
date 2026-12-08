package zb.pl.map.firelord;

import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import zb.pl.PortalLabRuntime;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;

/** Firelord shield presentation. The encounter owns the health and phase transitions. */
final class FirelordShield {
    private static final double[][] RING = {
            {0, -1.5, -0.232, -1.485, -0.45, -1.432},
            {-0.667, -1.343, -0.862, -1.23, -1.042, -1.08},
            {-1.193, -0.907, -1.32, -0.72, -1.41, -0.51},
            {-1.47, -0.285, -1.5, -0.06, -1.492, 0.173},
            {-1.448, 0.398, -1.373, 0.615, -1.26, 0.818},
            {-1.117, 0.998, -0.953, 1.155, -0.765, 1.29},
            {-0.562, 1.395, -0.345, 1.462, -0.112, 1.492},
            {0.112, 1.492, 0.345, 1.462, 0.562, 1.395},
            {0.765, 1.29, 0.953, 1.155, 1.117, 0.998},
            {1.26, 0.818, 1.373, 0.615, 1.448, 0.398},
            {1.492, 0.173, 1.5, -0.06, 1.47, -0.285},
            {1.41, -0.51, 1.32, -0.72, 1.193, -0.907},
            {1.042, -1.08, 0.862, -1.23, 0.667, -1.343},
            {0.45, -1.432, 0.232, -1.485, 0, -1.5}
    };
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private int frame;
    private long lastHit = Long.MIN_VALUE;

    FirelordShield(ServerWorld world, FirelordVisuals visuals) {
        this.world = world;
        this.visuals = visuals;
    }

    void tick(ZombieEntity body) {
        var points = RING[frame];
        frame = (frame + 1) % RING.length;
        var origin = body.getPos().add(0, 1, 0);
        for (var viewer : world.getPlayers()) {
            var detail = PortalLabRuntime.particleDetail(viewer, false);
            if (detail == PlPreferences.Detail.OFF) continue;
            var offset = viewer.getEyePos().subtract(origin);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(offset.z, offset.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(offset.y, offset.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            var forward = FirelordProjectiles.direction(yaw, pitch + 90);
            var up = FirelordProjectiles.direction(yaw, pitch);
            var left = up.crossProduct(forward);
            for (int index = 0; index < points.length; index += 2) {
                if (detail == PlPreferences.Detail.FEWER && visuals.fewerChance(1) < 0) continue;
                var at = origin.add(forward.multiply(points[index + 1]).add(left.multiply(points[index])));
                world.spawnParticles(viewer, ParticleTypes.END_ROD, true, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
    }

    void blocked(ZombieEntity body) {
        long tick = world.getTime();
        if (lastHit == tick) return;
        lastHit = tick;
        var center = body.getPos().add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, center, 30, 15, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, center, 1, visuals.fewerChance(1), 0);
        visuals.sound(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.RECORDS, body.getPos(), 3, 2);
    }

    void clear() {
        frame = 0;
        lastHit = Long.MIN_VALUE;
    }
}
