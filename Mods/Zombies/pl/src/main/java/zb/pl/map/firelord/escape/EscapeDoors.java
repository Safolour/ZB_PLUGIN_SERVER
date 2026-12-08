package zb.pl.map.firelord.escape;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.map.ArenaTerrain;
import zb.pl.presentation.MatchNotices;

/** Timed door movement with separate queued and open states for collision and route selection. */
final class EscapeDoors {
    enum State { CLOSED, QUEUED, OPEN }
    private final ServerWorld world;
    private final ArenaTerrain terrain;
    static final int OPEN_DELAY = 100;
    // Same-tick countdowns finish in the order they were queued, as in the original timer.
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private final Set<String> open = new HashSet<>();
    private boolean prepared;

    EscapeDoors(ServerWorld world, ArenaTerrain terrain) {
        this.world = world;
        this.terrain = terrain;
    }

    void prepare() {
        restoreClosedBlocks();
        prepared = true;
    }

    void restoreClosedBlocks() {
        for (var gate : EscapeLayout.PL.gates().values()) copy(gate, false);
    }

    State state(String name) {
        if (open.contains(name)) return State.OPEN;
        return pending.containsKey(name) ? State.QUEUED : State.CLOSED;
    }

    boolean touchesClosedDoor(Vec3d position) {
        return EscapeLayout.PL.gates().entrySet().stream()
                .anyMatch(entry -> state(entry.getKey()) != State.OPEN && entry.getValue().touches(position));
    }

    void queue(String name) {
        if (!prepared || state(name) != State.CLOSED) return;
        pending.put(name, world.getTime() + OPEN_DELAY);
        announce("zb.zombie.firelord.11.9");
    }

    void tick() {
        if (pending.isEmpty()) return;
        var opened = new ArrayList<String>();
        long now = world.getTime();
        pending.forEach((name, deadline) -> {
            if (now >= deadline) opened.add(name);
        });
        for (var name : opened) {
            pending.remove(name);
            var gate = EscapeLayout.PL.gates().get(name);
            copy(gate, true);
            open.add(name);
            announce("zb.zombie.firelord.11.10");
            var center = Vec3d.ofBottomCenter(gate.target()).add((gate.dimensions().getX() - 1) / 2.0, 0,
                    (gate.dimensions().getZ() - 1) / 2.0);
            playOpeningSound(center);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center.add(0, 2, 0), 8, 8, 1, 1, 1, 0);
        }
    }

    void clear() {
        pending.clear();
        if (prepared) for (var name : open) copy(EscapeLayout.PL.gates().get(name), false);
        open.clear();
        prepared = false;
    }

    private void copy(EscapeLayout.Gate gate, boolean opening) {
        var source = gate.source(opening);
        var destination = gate.target();
        var size = gate.dimensions();
        ensureLoaded(source.getX(), source.getZ(), size.getX(), size.getZ());
        ensureLoaded(destination.getX(), destination.getZ(), size.getX(), size.getZ());
        terrain.copyAuthored(source, size, destination);
    }

    private void ensureLoaded(int x, int z, int xSize, int zSize) {
        for (int cx = x >> 4; cx <= (x + xSize - 1) >> 4; cx++) {
            for (int cz = z >> 4; cz <= (z + zSize - 1) >> 4; cz++) world.getChunk(cx, cz);
        }
    }

    private void playOpeningSound(Vec3d center) {
        // The original command used minimumVolume=1. Outside the normal audible range, the sound
        // stays oriented toward the gate, but its point is moved to two blocks from the listener.
        var sound = RegistryEntry.of(SoundEvents.ENTITY_GENERIC_EXPLODE.value());
        double reach = sound.value().getDistanceToTravel(2);
        long seed = world.getRandom().nextLong();
        for (var player : world.getPlayers()) {
            Vec3d origin = player.getPos();
            boolean nearby = center.squaredDistanceTo(origin) <= reach * reach;
            Vec3d at = nearby ? center : origin.add(center.subtract(origin).normalize().multiply(2));
            player.networkHandler.sendPacket(new PlaySoundS2CPacket(sound, SoundCategory.HOSTILE,
                    at.x, at.y, at.z, nearby ? 2 : 1, 1, seed));
        }
    }

    private void announce(String key) {
        var text = Text.translatable(key);
        for (var player : world.getPlayers()) {
            MatchNotices.subtitleCue(player, text, 60);
            player.sendMessage(text, false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 2);
        }
    }
}
