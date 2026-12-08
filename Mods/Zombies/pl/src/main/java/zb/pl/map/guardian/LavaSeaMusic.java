package zb.pl.map.guardian;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import zb.pl.presentation.ArenaRecords;

/** The R30 records are delivered from the same two listening points as the old map. */
final class LavaSeaMusic {
    private static final Identifier INTRO = track("intro");
    private static final Identifier LOOP = track("loop");
    private final ServerWorld world;
    private Identifier playing;
    private long nextTrackAt;

    LavaSeaMusic(ServerWorld world) { this.world = world; }

    void start() {
        stopTracks();
        ArenaRecords.announce(world, "zb.sound.traversing_the_primordial_lava_sea", "Li_Him");
        play(INTRO, 513);
    }

    void tick() {
        if (playing == null || world.getTime() < nextTrackAt) return;
        stopTracks();
        play(LOOP, 2_560);
    }

    void join(ServerPlayerEntity player) {
        if (playing != null) ArenaRecords.play(player, playing);
    }

    private void play(Identifier track, int length) {
        playing = track;
        nextTrackAt = world.getTime() + length;
        world.getPlayers().forEach(this::join);
    }

    void stop() {
        if (playing == null) return;
        stopTracks();
        playing = null;
    }

    private void stopTracks() {
        for (var player : world.getPlayers()) {
            ArenaRecords.stop(player, INTRO);
            ArenaRecords.stop(player, LOOP);
        }
    }

    private static Identifier track(String part) {
        return Identifier.ofVanilla("custom.traversing_the_primordial_lava_sea_" + part);
    }
}
