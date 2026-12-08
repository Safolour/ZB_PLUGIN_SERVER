package zb.pl.mixin;

import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TextDisplayEntity.class)
public interface DisplayText {
    @Invoker("setText") void zb$text(Text value);
    @Invoker("setTextOpacity") void zb$opacity(byte value);
    @Invoker("setBackground") void zb$background(int argb);
    @Invoker("setDisplayFlags") void zb$flags(byte flags);
}
