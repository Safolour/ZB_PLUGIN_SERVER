package zb.pl.presentation;

import java.util.Locale;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.player.PlayerRecovery;
import zb.pl.weapon.GunModule;

/** Original results in chat and title, using counters from the Java modules. */
public final class MatchResultDisplay {
    private MatchResultDisplay() {}

    public static void defeat(ServerPlayerEntity player, int round, int elapsedTicks, PlayerRecovery.Counts recovery,
                              GunModule.ShotCounts shot, int kills, int doors) {
        end(player, round, elapsedTicks, recovery, shot, kills, doors, false);
    }

    public static void victory(ServerPlayerEntity player, int round, int elapsedTicks, PlayerRecovery.Counts recovery,
                               GunModule.ShotCounts shot, int kills, int doors) {
        end(player, round, elapsedTicks, recovery, shot, kills, doors, true);
    }

    private static void end(ServerPlayerEntity player, int round, int elapsedTicks, PlayerRecovery.Counts recovery,
                            GunModule.ShotCounts shot, int kills, int doors, boolean victory) {
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDER_DRAGON_DEATH, victory ? SoundCategory.MASTER : SoundCategory.AMBIENT, 5, 0);
        MatchNotices.resultTitle(player, Text.translatable(victory ? "zb.game.title.1" : "zb.game.title.3"),
                Text.translatable("zb.game.title.2", number(round, Formatting.GRAY)));
        String time = time(elapsedTicks);
        int accuracy = percent(shot.hits(), shot.shots());
        int headshots = percent(shot.headshots(), shot.hits());
        int[] counts = {recovery.downs(), recovery.deaths(), kills, recovery.saves(), doors, accuracy, headshots};
        for (int line = 1; line <= 13; line++) {
            String key = "zb.game.tellraw.end." + line;
            if (line == 3) {
                player.sendMessage(Text.translatable(key, Text.literal(time).formatted(Formatting.WHITE, Formatting.BOLD),
                        Text.literal(Integer.toString(round)).formatted(Formatting.RED, Formatting.BOLD)), false);
            } else if (line >= 5 && line <= 11) {
                var message = Text.translatable(key, number(counts[line - 5], Formatting.GREEN));
                if (line >= 10) message.append(Text.literal("%").formatted(Formatting.GREEN));
                player.sendMessage(message, false);
            } else player.sendMessage(Text.translatable(key), false);
        }
    }

    public static void roundComplete(ServerPlayerEntity player, int round, int elapsedTicks) {
        player.sendMessage(Text.translatable("zb.game.tellraw.finish_round.0"), false);
        player.sendMessage(Text.translatable("zb.game.tellraw.finish_round.1", number(round, Formatting.RED),
                Text.literal(time(elapsedTicks)).formatted(Formatting.GREEN)), false);
        player.sendMessage(Text.translatable("zb.game.tellraw.finish_round.2"), false);
    }

    private static String time(int elapsedTicks) {
        int seconds = elapsedTicks / 20;
        if (seconds < 3600) return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    private static Text number(int number, Formatting color) { return Text.literal(Integer.toString(number)).formatted(color); }

    private static int percent(int value, int total) { return total == 0 ? 0 : (int) (100L * value / total); }
}
