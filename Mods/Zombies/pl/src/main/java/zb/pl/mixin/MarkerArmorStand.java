package zb.pl.mixin;

import net.minecraft.entity.decoration.ArmorStandEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ArmorStandEntity.class)
public interface MarkerArmorStand {
    @Invoker("setMarker") void zb$setMarker(boolean marker);
    @Invoker("setSmall") void zb$setSmall(boolean small);
    @Invoker("setShowArms") void zb$setArms(boolean showArms);
}
