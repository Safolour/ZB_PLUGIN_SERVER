package zb.pl.map.origin;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import zb.pl.presentation.ArenaRecords;

/** The three Origin records share two emitters and keep independent intro lengths. */
final class OriginMusic {
    private static final int[] INTRO = {993, 52, 418};
    private static final int[] LOOP = {1553, 1227, 1431};
    private final ServerWorld world;
    private Identifier playing;
    private int phase;
    private long nextTrackAt;

    OriginMusic(ServerWorld world) { this.world = world; }

    void start(int number) {
        stopRecords();
        phase = number;
        if (phase == 1) ArenaRecords.announce(world, "zb.sound.origin", "Li_Him");
        play(true);
    }

    void tick() {
        if (phase == 0 || world.getTime() < nextTrackAt) return;
        stopRecords();
        play(false);
    }

    void join(ServerPlayerEntity player) {
        if (playing != null) ArenaRecords.play(player, playing);
    }

    void stop() {
        if (phase != 0) stopRecords();
        phase = 0;
        playing = null;
        nextTrackAt = 0;
    }

    private void stopRecords() {
        for (var player : world.getPlayers()) for (int part = 1; part <= 3; part++) {
            ArenaRecords.stop(player, track(part, true));
            ArenaRecords.stop(player, track(part, false));
        }
    }

    private void play(boolean intro) {
        playing = track(phase, intro);
        nextTrackAt = world.getTime() + (intro ? INTRO : LOOP)[phase - 1];
        for (var player : world.getPlayers()) ArenaRecords.play(player, playing, 1);
    }

    private static Identifier track(int phase, boolean intro) {
        return Identifier.ofVanilla("custom.origin_p" + phase + (intro ? "_intro" : "_loop"));
    }
}
