package zb.pl.presentation;

import java.util.List;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Music emitted from the lab and the core in the original client mix. */
public final class ArenaRecords {
    private static final List<Vec3d> EMITTERS = List.of(new Vec3d(281.5, 93, 125.5), new Vec3d(369.5, 93, 269.5));

    private static final float VOLUME = 100;

    private ArenaRecords() {}

    public static void announce(ServerWorld world, String titleKey, String composer) {
        var caption = Text.translatable("zb.bgm.tellraw.0", Text.translatable(titleKey).formatted(Formatting.AQUA),
                Text.literal(composer).formatted(Formatting.GOLD));
        world.getPlayers().forEach(player -> player.sendMessage(caption, false));
    }

    public static void play(ServerPlayerEntity player, Identifier track) { play(player, track, 2); }

    public static void play(ServerPlayerEntity player, Identifier track, int repeats) {
        var sound = RegistryEntry.of(SoundEvent.of(track));
        double range = sound.value().getDistanceToTravel(VOLUME);
        for (var emitter : EMITTERS) {
            if (player.squaredDistanceTo(emitter) > range * range) continue;
            for (int repeat = 0; repeat < repeats; repeat++) {
                player.networkHandler.sendPacket(new PlaySoundS2CPacket(sound, SoundCategory.RECORDS,
                        emitter.x, emitter.y, emitter.z, VOLUME, 1, player.getRandom().nextLong()));
            }
        }
    }

    public static void stop(ServerPlayerEntity player, Identifier track) {
        player.networkHandler.sendPacket(new StopSoundS2CPacket(track, null));
    }
}
