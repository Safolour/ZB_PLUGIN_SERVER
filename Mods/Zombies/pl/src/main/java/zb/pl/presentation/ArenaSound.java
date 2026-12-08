package zb.pl.presentation;

import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;

/** Plays authored positional cues with the original command's range and minimum volume. */
public final class ArenaSound {
    private ArenaSound() {}

    public static void at(ServerWorld world, Vec3d source, SoundEvent sound, SoundCategory category, float volume, float pitch) {
        at(world, source, sound, category, volume, pitch, 0);
    }

    public static void at(ServerWorld world, Vec3d source, SoundEvent sound, SoundCategory category,
                          float volume, float pitch, float minimum) {
        at(world, source, sound, category, volume, pitch, minimum, Double.POSITIVE_INFINITY);
    }

    public static void at(ServerWorld world, Vec3d source, SoundEvent sound, SoundCategory category,
                          float volume, float pitch, float minimum, double audienceRadius) {
        var entry = cue(sound);
        double range = entry.value().getDistanceToTravel(volume);
        long seed = world.getRandom().nextLong();
        for (var viewer : world.getPlayers()) {
            double distance = viewer.squaredDistanceTo(source);
            if (distance > audienceRadius * audienceRadius) continue;
            if (distance <= range * range) {
                send(viewer, entry, source, category, volume, pitch, seed);
            } else if (minimum > 0) {
                Vec3d position = viewer.getPos();
                Vec3d near = position.add(source.subtract(position).normalize().multiply(2));
                send(viewer, entry, near, category, minimum, pitch, seed);
            }
        }
    }

    public static void personal(ServerPlayerEntity viewer, SoundEvent sound, SoundCategory category, float volume, float pitch) {
        personal(viewer, viewer.getPos(), sound, category, volume, pitch);
    }

    public static void personal(ServerPlayerEntity viewer, Vec3d source, SoundEvent sound, SoundCategory category,
                                float volume, float pitch) {
        send(viewer, cue(sound), source, category, volume, pitch, viewer.getWorld().getRandom().nextLong());
    }

    private static RegistryEntry<SoundEvent> cue(SoundEvent sound) {
        return RegistryEntry.of(SoundEvent.of(sound.id()));
    }

    private static void send(ServerPlayerEntity viewer, RegistryEntry<SoundEvent> sound, Vec3d at, SoundCategory category,
                             float volume, float pitch, long seed) {
        viewer.networkHandler.sendPacket(new PlaySoundS2CPacket(sound, category, at.x, at.y, at.z, volume, pitch, seed));
    }
}
