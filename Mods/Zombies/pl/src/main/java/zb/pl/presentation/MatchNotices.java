package zb.pl.presentation;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.packet.s2c.play.ClearTitleS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

public final class MatchNotices {
    private static final Identifier TRANSITION_FONT = Identifier.ofVanilla("screen/transition");
    private static final Text WHITE_FLASH = Text.literal("\uF002");
    private static final int NUCLEAR_FLASH_TICKS = 74;
    private static final Map<ServerPlayerEntity, Long> colorTitleUntil = new WeakHashMap<>();

    public enum Transition {
        IRIS("\uE000"), NOISE("\uE004");

        private final String glyph;
        Transition(String glyph) { this.glyph = glyph; }
    }

    private MatchNotices() {}

    /** The shared pack renders these title glyphs as full-screen effects, not visible text. */
    public static Text screenTransition(Transition effect, int tint) {
        return Text.literal(effect.glyph).styled(style -> style.withFont(TRANSITION_FONT).withColor(tint));
    }

    public static void welcome(ServerPlayerEntity player) {
        title(player, Text.translatable("zb.waitlobby.title.1"),
                Text.translatable("zb.waitlobby.subtitle." + (1 + player.getRandom().nextInt(4))), 20, 100, 20);
    }

    public static void countdown(ServerPlayerEntity player, int seconds) {
        if (seconds != 20 && seconds != 10 && (seconds < 1 || seconds > 5)) return;
        Formatting chatColor = seconds == 20 ? Formatting.YELLOW : seconds == 10 ? Formatting.GOLD : Formatting.RED;
        player.sendMessage(Text.translatable("zb.waitlobby.tellraw_countdown." + (seconds == 1 ? "1" : "0"),
                Text.literal(Integer.toString(seconds)).formatted(chatColor)), false);
        if (seconds != 20) {
            Formatting color = seconds == 10 ? Formatting.GREEN : seconds >= 4 ? Formatting.YELLOW : Formatting.RED;
            title(player, Text.literal(Integer.toString(seconds)).formatted(color), null, 0, 60, 20);
        }
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), SoundCategory.AMBIENT, 2, 1);
    }

    public static void round(ServerPlayerEntity player, int number, boolean sound, boolean showTitle) {
        if (showTitle) {
            title(player, Text.translatable("zb.game.round.title.0", Text.literal(Integer.toString(number)).formatted(Formatting.RED)),
                    Text.empty(), 20, 100, 20);
        }
        if (sound) player.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.RECORDS, 1, 0);
    }

    public static void resetTitle(ServerPlayerEntity player) {
        if (!colorTitleActive(player)) clearTitle(player);
    }

    public static void resetScene(ServerPlayerEntity player) {
        colorTitleUntil.remove(player);
        clearTitle(player);
    }

    public static void refreshTitle(ServerPlayerEntity player, Text title, int in, int stay, int out) {
        if (!colorTitleActive(player)) directTitle(player, title, null, in, stay, out);
    }

    /** Sends an unguarded title script in times, title, subtitle order, keeping the color timer. */
    public static void directTitle(ServerPlayerEntity player, Text title, Text subtitle, int in, int stay, int out) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(in, stay, out));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
        if (subtitle != null) player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    /** Replace only the subtitle, while preserving an active color overlay. */
    public static void replaceSubtitle(ServerPlayerEntity player, Text subtitle) {
        if (!colorTitleActive(player)) player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    /** Scripted cues that set a blank title and then replace its subtitle without clearing the title layer first. */
    public static void subtitleCue(ServerPlayerEntity player, Text subtitle, int stay) {
        if (colorTitleActive(player)) return;
        refreshTitle(player, Text.empty(), 0, stay, 0);
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    public static void title(ServerPlayerEntity player, Text title, Text subtitle, int in, int stay, int out) {
        if (!colorTitleActive(player)) sendTitle(player, title, subtitle, in, stay, out);
    }

    public static void titleThenSubtitle(ServerPlayerEntity player, Text title, Text subtitle, int stay, int out) {
        if (colorTitleActive(player)) return;
        clearTitle(player);
        refreshTitle(player, title, 0, stay, out);
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    /** Update a scripted title without clearing its current timing or prior overlay packets. */
    public static void titleCue(ServerPlayerEntity player, Text title, Text subtitle) {
        if (!colorTitleActive(player)) sendTitleText(player, title, subtitle);
    }

    public static void titleCue(ServerPlayerEntity player, Text title, Text subtitle, int in, int stay, int out) {
        if (colorTitleActive(player)) return;
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(in, stay, out));
        sendTitleText(player, title, subtitle);
    }

    public static void powerupTitle(ServerPlayerEntity player, Text subtitle) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(20, 60, 10));
        if (colorTitleActive(player)) return;
        player.networkHandler.sendPacket(new TitleS2CPacket(Text.empty()));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    public static void nuclearWarning(ServerPlayerEntity player, Text subtitle) {
        laserWarning(player, subtitle, 100);
    }

    public static void laserWarning(ServerPlayerEntity player, Text subtitle, int stay) {
        if (colorTitleActive(player)) return;
        clearTitle(player);
        refreshTitle(player, Text.translatable("zb.zombie.laser"), 0, stay, 0);
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    /** The color overlay owns the title layer while its fade is running. */
    public static boolean nuclearFlash(ServerPlayerEntity player) {
        return whiteFlash(player, 3, 20, 50, NUCLEAR_FLASH_TICKS);
    }

    public static void radiationFlash(ServerPlayerEntity player) {
        if (!nuclearFlash(player)) colorTitleUntil.put(player, player.getWorld().getTime() + NUCLEAR_FLASH_TICKS);
    }

    public static void magmaFlash(ServerPlayerEntity player) {
        if (!colorTitleActive(player)) sendTitle(player, Text.literal("\uF001"), Text.empty(), 10, 30, 10);
        colorTitleUntil.put(player, player.getWorld().getTime() + 50);
    }

    public static void resonanceFlash(ServerPlayerEntity player) { whiteFlash(player, 0, 0, 40, 41); }

    private static boolean whiteFlash(ServerPlayerEntity player, int fadeIn, int stay, int fadeOut, int lock) {
        if (colorTitleActive(player)) return false;
        sendTitle(player, WHITE_FLASH, Text.empty(), fadeIn, stay, fadeOut);
        colorTitleUntil.put(player, player.getWorld().getTime() + lock);
        return true;
    }

    /** The original result screen takes priority over an active color overlay. */
    static void resultTitle(ServerPlayerEntity player, Text title, Text subtitle) {
        colorTitleUntil.remove(player);
        clearTitle(player);
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(0, 2000, 0));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
    }

    private static boolean colorTitleActive(ServerPlayerEntity player) {
        Long until = colorTitleUntil.get(player);
        if (until == null) return false;
        if (player.getWorld().getTime() < until) return true;
        colorTitleUntil.remove(player);
        return false;
    }

    private static void clearTitle(ServerPlayerEntity player) {
        player.networkHandler.sendPacket(new ClearTitleS2CPacket(true));
    }

    private static void sendTitle(ServerPlayerEntity player, Text title, Text subtitle, int in, int stay, int out) {
        clearTitle(player);
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(in, stay, out));
        sendTitleText(player, title, subtitle);
    }

    private static void sendTitleText(ServerPlayerEntity player, Text title, Text subtitle) {
        if (subtitle != null) player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
    }
}
