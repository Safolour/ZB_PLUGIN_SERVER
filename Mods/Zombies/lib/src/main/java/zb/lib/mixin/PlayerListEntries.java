package zb.lib.mixin;

import java.util.List;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerListS2CPacket.class)
public interface PlayerListEntries {
    @Mutable @Accessor("entries")
    void zombies$setEntries(List<PlayerListS2CPacket.Entry> entries);
}
