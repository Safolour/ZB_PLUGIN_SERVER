package zb.pl.map.firelord.escape;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;

/** Owns the two authored portals, their particle rings and the team return veil. */
final class EscapeReturnPortals {
    static final Vec3d DESTINATION = new Vec3d(300.5, 100, 132.5);
    static final int FRAMES = 20;
    private static final int REVEAL = 70, ARRIVAL = 72;

    enum Portal {
        RED(new Box(387.75, 112, 287.5, 389.25, 116, 289.5), new Vec3d(388.5, 114.7, 288.5),
                false, 0xff0101, 0x000000, 0x9a0000),
        PURPLE(new Box(376.5, 112, 298.75, 378.5, 116, 300.25), new Vec3d(377.5, 114.7, 299.5),
                true, 0xbe00e0, 0x2900f7, 0x8900ce);

        private final Box opening;
        private final Vec3d center;
        private final boolean alongX;
        private final DustColorTransitionParticleEffect dust;
        private final int tint;

        Portal(Box opening, Vec3d center, boolean alongX, int color, int fadeTo, int tint) {
            this.opening = opening;
            this.center = center;
            this.alongX = alongX;
            this.dust = new DustColorTransitionParticleEffect(color, fadeTo, 1.5f);
            this.tint = tint;
        }

        boolean touches(Box player) { return opening.intersects(player); }

        Vec3d frame(int index) {
            double angle = 2 * Math.PI * index / FRAMES;
            double offset = Math.sin(angle);
            return new Vec3d(decimal(center.x + (alongX ? offset : 0)),
                    decimal(center.y + 1.75 * Math.cos(angle)),
                    decimal(center.z + (alongX ? 0 : offset)));
        }

        private static double decimal(double coordinate) { return Math.round(coordinate * 100_000) / 100_000.0; }
    }

    private final ServerWorld world;
    private final Predicate<ServerPlayerEntity> eligible;
    private Portal selected;
    private int frame, age;

    EscapeReturnPortals(ServerWorld world, Predicate<ServerPlayerEntity> eligible) {
        this.world = world;
        this.eligible = eligible;
    }

    boolean returning() { return selected != null; }

    /** Called only after the master switch; a return becomes final two ticks after the reveal. */
    boolean tick(List<ServerPlayerEntity> active) {
        if (selected == null) {
            selected = select(active);
            if (selected != null) veil(MatchNotices.Transition.NOISE, 40, 160, 0);
        } else {
            ++age;
            if (age == REVEAL) veil(MatchNotices.Transition.IRIS, 0, 5, 30);
            if (age >= ARRIVAL) return true;
        }
        frame = (frame + 1) % FRAMES;
        for (Portal portal : Portal.values()) PlParticles.otherLevels(world, portal.dust, portal.frame(frame), 0, 0, 0);
        return false;
    }

    private Portal select(List<ServerPlayerEntity> active) {
        for (Portal portal : Portal.values()) {
            if (active.stream().anyMatch(player -> eligible.test(player) && portal.touches(player.getBoundingBox()))) return portal;
        }
        return null;
    }

    void playArrival() {
        world.playSound(null, DESTINATION.x, DESTINATION.y, DESTINATION.z, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, 10, 0);
        world.playSound(null, DESTINATION.x, DESTINATION.y, DESTINATION.z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 10, 0);
    }

    void clear() {
        selected = null;
        age = 0;
    }

    private void veil(MatchNotices.Transition effect, int in, int stay, int out) {
        var title = MatchNotices.screenTransition(effect, selected.tint);
        world.getPlayers().forEach(player -> MatchNotices.title(player, title, Text.empty(), in, stay, out));
    }
}
