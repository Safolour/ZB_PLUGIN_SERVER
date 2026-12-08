package zb.pl.map.firelord;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import zb.pl.presentation.ArenaRecords;

/** R40's records run on encounter ticks and are also sent to new connections. */
final class FirelordMusic {
    private enum Record {
        ASSAULT("firelord_p1", "zb.sound.firelord", 578, 2910),
        ESCAPE("firelord_p2", "zb.sound.firelord_p2_intro", 561, 2732);

        final String announcement;
        final Identifier intro, loop;
        final int introTicks, loopTicks;

        Record(String name, String announcement, int introTicks, int loopTicks) {
            this.announcement = announcement;
            this.introTicks = introTicks;
            this.loopTicks = loopTicks;
            intro = Identifier.ofVanilla("custom." + name + "_intro");
            loop = Identifier.ofVanilla("custom." + name + "_loop");
        }
    }
    private final ServerWorld world;
    private Record record;
    private Identifier playing;
    private long nextTrackAt;

    FirelordMusic(ServerWorld world) { this.world = world; }

    void start() { start(Record.ASSAULT); }
    void escape() { start(Record.ESCAPE); }

    private void start(Record next) {
        stopTracks();
        record = next;
        ArenaRecords.announce(world, next.announcement, "Li_Him");
        play(record.intro, record.introTicks);
    }

    void tick() {
        if (playing == null || world.getTime() < nextTrackAt) return;
        stopTracks();
        play(record.loop, record.loopTicks);
    }

    void join(ServerPlayerEntity player) {
        if (playing != null) ArenaRecords.play(player, playing);
    }

    void stop() {
        if (playing == null) return;
        stopTracks();
        playing = null;
    }

    private void stopTracks() {
        world.getPlayers().forEach(player -> {
            for (var old : Record.values()) {
                ArenaRecords.stop(player, old.intro);
                ArenaRecords.stop(player, old.loop);
            }
        });
    }

    private void play(Identifier track, int duration) {
        playing = track;
        nextTrackAt = world.getTime() + duration;
        world.getPlayers().forEach(this::join);
    }
}
