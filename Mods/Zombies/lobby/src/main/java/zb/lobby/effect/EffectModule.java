package zb.lobby.effect;

import java.time.LocalTime;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.VibrationParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.event.BlockPositionSource;
import zb.lib.settings.PlayerSettings.Particles;

/** Drives the original lobby decorations from the server tick. */
public final class EffectModule {
    // The original positioned, summon and particle commands center integer X/Z on the block.
    private static final Vec3d SPRING_CENTER = Vec3d.ofBottomCenter(new BlockPos(161, 95, 660));
    private static final Vec3d SUMMER_VIEW_CENTER = Vec3d.ofBottomCenter(new BlockPos(482, 100, 660));
    private static final BlockPos SUMMER_ORIGIN_BLOCK = new BlockPos(482, 117, 660);
    private static final Vec3d SUMMER_ORIGIN = Vec3d.ofBottomCenter(SUMMER_ORIGIN_BLOCK);
    private static final VibrationParticleEffect SUMMER_VIBRATION = new VibrationParticleEffect(
            new BlockPositionSource(SUMMER_ORIGIN_BLOCK), 40);
    private static final Vec3d WINTER_SNOW_CENTER = Vec3d.ofBottomCenter(new BlockPos(1124, 106, 660));

    private final WinterClockEffect winterClock = new WinterClockEffect();
    private int summerFrame;

    public void tick(ServerWorld world, LocalTime localTime, Function<UUID, Particles> preferences) {
        ParticleAudience audience = new ParticleAudience(world, preferences);
        if (audience.hasViewer(SPRING_CENTER, 20)) {
            audience.spawn(ParticleTypes.CHERRY_LEAVES, true, false,
                    SPRING_CENTER.x, SPRING_CENTER.y, SPRING_CENTER.z, 10, 20, 20, 20, 0);
        }
        if (audience.hasViewer(SUMMER_VIEW_CENTER, 33)) {
            renderSummer(audience);
        }
        if (!audience.isEmpty()) {
            audience.spawn(ParticleTypes.SNOWFLAKE, true, false,
                    WINTER_SNOW_CENTER.x, WINTER_SNOW_CENTER.y, WINTER_SNOW_CENTER.z, 100, 40, 40, 40, 0);
        }
        winterClock.tick(world, localTime, audience);
    }

    public void stop() {
        summerFrame = 0;
        winterClock.clear();
    }

    private void renderSummer(ParticleAudience audience) {
        audience.spawn(ParticleTypes.GLOW, SUMMER_ORIGIN.x, SUMMER_ORIGIN.y, SUMMER_ORIGIN.z, 1, 5, 0, 5, 1);
        double vibrationYaw = Math.toRadians(summerFrame * 5.0);
        spawnSummerParticle(audience, SUMMER_VIBRATION, vibrationYaw, 10, 0, 0);
        spawnSummerParticle(audience, SUMMER_VIBRATION, vibrationYaw, -10, 0, 0);
        spawnSummerParticle(audience, SUMMER_VIBRATION, vibrationYaw, 0, 10, 0);
        spawnSummerParticle(audience, SUMMER_VIBRATION, vibrationYaw, 0, -10, 0);

        double rodYaw = Math.toRadians(summerFrame * -2.0);
        spawnSummerParticle(audience, ParticleTypes.END_ROD, rodYaw, 0, 9, 1);
        spawnSummerParticle(audience, ParticleTypes.END_ROD, rodYaw, 0, -9, 1);

        // Both rotations and the sonic boom cadence repeat after 360 ticks.
        summerFrame = (summerFrame + 1) % 360;
        if (summerFrame % 20 == 0) {
            audience.spawn(ParticleTypes.SONIC_BOOM, SUMMER_ORIGIN.x, SUMMER_ORIGIN.y, SUMMER_ORIGIN.z, 0, 0, 0, 0, 0);
        }
    }

    private static void spawnSummerParticle(ParticleAudience audience, ParticleEffect particle, double yaw,
                                            double left, double forward, int count) {
        double x = SUMMER_ORIGIN.x + left * Math.cos(yaw) - forward * Math.sin(yaw);
        double z = SUMMER_ORIGIN.z + left * Math.sin(yaw) + forward * Math.cos(yaw);
        audience.spawn(particle, x, SUMMER_ORIGIN.y, z, count, 0, 0, 0, 0);
    }
}
