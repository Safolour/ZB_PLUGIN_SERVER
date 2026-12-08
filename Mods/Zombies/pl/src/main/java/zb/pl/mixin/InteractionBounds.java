package zb.pl.mixin;

import net.minecraft.entity.decoration.InteractionEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(InteractionEntity.class)
public interface InteractionBounds {
    @Invoker("setInteractionWidth") void zb$width(float width);
    @Invoker("setInteractionHeight") void zb$height(float height);
}
