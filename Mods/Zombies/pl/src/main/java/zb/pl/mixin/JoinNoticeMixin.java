package zb.pl.mixin;

import net.minecraft.server.PlayerManager;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import zb.pl.Zombies;

/** A map with its own admission announcements handles the join message. */
@Mixin(PlayerManager.class)
abstract class JoinNoticeMixin {
    @Redirect(method = "onPlayerConnect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/PlayerManager;broadcast(Lnet/minecraft/text/Text;Z)V"))
    private void zb$skipVanillaJoinAnnouncement(PlayerManager manager, Text message, boolean overlay) {
        var map = Zombies.map();
        if (map == null || !map.announcesAdmission()) manager.broadcast(message, overlay);
    }
}
