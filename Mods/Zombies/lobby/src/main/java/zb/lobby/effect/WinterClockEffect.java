package zb.lobby.effect;

import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Renders the winter lobby clock and owns its temporary numeral displays. */
final class WinterClockEffect {
    private static final Vec3d VIEW_CENTER = new Vec3d(1124, 100, 660);
    private static final Vec3d CLOCK_CENTER = Vec3d.ofCenter(new BlockPos(1124, 127, 660));
    private static final double VIEW_RADIUS_SQUARED = 50 * 50;
    private static final int FRAME_INTERVAL = 10;
    private static final String LABEL_KEY_PREFIX = "zb.mainlobby.effect.winter_clock.";

    private final Map<HourMark, TextDisplayEntity> labels = new EnumMap<>(HourMark.class);
    private int frame;
    private LocalTime lastSecond;

    void tick(ServerWorld world, LocalTime localTime, ParticleAudience audience) {
        if (world.getPlayers().stream().noneMatch(player -> player.squaredDistanceTo(VIEW_CENTER) <= VIEW_RADIUS_SQUARED)) {
            clear();
            return;
        }

        ensureLabels(world);
        if (frame == 0) {
            render(audience, localTime.withNano(0));
        }
        frame = (frame + 1) % FRAME_INTERVAL;
    }

    void clear() {
        labels.values().forEach(TextDisplayEntity::discard);
        labels.clear();
        frame = 0;
        lastSecond = null;
    }

    private void render(ParticleAudience audience, LocalTime time) {
        renderRing(audience, 11, 138);
        renderRing(audience, 2, 25);

        int second = time.getSecond();
        int secondOfHour = time.getMinute() * 60 + second;
        double hourAngle = Math.toRadians(((time.getHour() % 12) * 3600 + secondOfHour) / 120.0);
        double minuteAngle = Math.toRadians(secondOfHour / 10.0);
        double secondAngle = Math.toRadians(second * 6.0);
        renderHand(audience, ParticleTypes.END_ROD, hourAngle, -2, 30);
        renderHand(audience, ParticleTypes.END_ROD, minuteAngle, -2, 40);
        Vec3d secondTip = renderHand(audience, ParticleTypes.WAX_OFF, secondAngle, -3, 54);

        if (!time.equals(lastSecond)) {
            renderSecondBurst(audience, secondTip);
            lastSecond = time;
        }
    }

    private static void renderRing(ParticleAudience audience, double radius, int segments) {
        for (int step = 0; step <= segments; step++) {
            double angle = step * Math.TAU / segments;
            audience.spawn(ParticleTypes.END_ROD, true, false,
                    CLOCK_CENTER.x - radius * Math.sin(angle), CLOCK_CENTER.y,
                    CLOCK_CENTER.z - radius * Math.cos(angle), 0, 0, 0, 0, 0);
        }
    }

    private static Vec3d renderHand(ParticleAudience audience, ParticleEffect particle, double angle,
                                    double startRadius, int segments) {
        // The XII numeral sits on +Z, and III on +X.
        double dx = Math.sin(angle);
        double dz = Math.cos(angle);
        for (int step = 0; step <= segments; step++) {
            double radius = startRadius + step * 0.25;
            audience.spawn(particle, true, false, CLOCK_CENTER.x + radius * dx, CLOCK_CENTER.y,
                    CLOCK_CENTER.z + radius * dz, 1, 0, 0, 0, 0);
        }
        double tipRadius = startRadius + segments * 0.25;
        return CLOCK_CENTER.add(tipRadius * dx, 0, tipRadius * dz);
    }

    private static void renderSecondBurst(ParticleAudience audience, Vec3d tip) {
        for (int step = 0; step < 12; step++) {
            double angle = step * Math.TAU / 12;
            audience.spawn(ParticleTypes.END_ROD, true, false, tip.x, tip.y, tip.z,
                    0, -Math.sin(angle), 0, -Math.cos(angle), 0.05);
        }
    }

    private void ensureLabels(ServerWorld world) {
        for (HourMark mark : HourMark.values()) {
            TextDisplayEntity current = labels.get(mark);
            if (current != null && !current.isRemoved()) {
                continue;
            }
            // A teleport can reach the lobby before the neighboring entity sections load.
            if (!world.isChunkLoaded(ChunkPos.toLong(BlockPos.ofFloored(mark.x, 127, mark.z)))) {
                continue;
            }
            TextDisplayEntity label = new ClockLabel(world);
            NbtWriteView data = NbtWriteView.create(ErrorReporter.EMPTY, world.getRegistryManager());
            data.put("text", TextCodecs.CODEC, Text.translatableWithFallback(LABEL_KEY_PREFIX + mark.hour, mark.roman));
            data.put("transformation", AffineTransformation.CODEC,
                    new AffineTransformation(null, null, new Vector3f(5), null));
            data.put("brightness", Brightness.CODEC, new Brightness(15, 15));
            data.putInt("background", 1);
            label.readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), data.getNbt()));
            label.refreshPositionAndAngles(mark.x, 127, mark.z, mark.yaw, 90);
            if (world.spawnEntity(label)) {
                labels.put(mark, label);
            }
        }
    }

    private enum HourMark {
        TWELVE(12, "XII", 1124.5, 670, 0),
        THREE(3, "III", 1134, 660.5, -90),
        SIX(6, "VI", 1124.5, 651, 180),
        NINE(9, "IX", 1115, 660.5, 90);

        private final int hour;
        private final String roman;
        private final double x;
        private final double z;
        private final float yaw;

        HourMark(int hour, String roman, double x, double z, float yaw) {
            this.hour = hour;
            this.roman = roman;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }
    }

    private static final class ClockLabel extends TextDisplayEntity {
        private ClockLabel(ServerWorld world) {
            super(EntityType.TEXT_DISPLAY, world);
        }

        @Override
        public boolean shouldSave() {
            return false;
        }
    }
}
