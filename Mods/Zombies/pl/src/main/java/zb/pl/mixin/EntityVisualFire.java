package zb.pl.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface EntityVisualFire {
    @Accessor("hasVisualFire") void zb$visualFire(boolean active);
}
