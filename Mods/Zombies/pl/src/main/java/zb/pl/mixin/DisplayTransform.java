package zb.pl.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface DisplayTransform {
    @Invoker("setBillboardMode") void zb$billboard(DisplayEntity.BillboardMode mode);
    @Invoker("setBrightness") void zb$brightness(Brightness value);
    @Invoker("setGlowColorOverride") void zb$glow(int color);
    @Invoker("setTransformation") void zb$transform(AffineTransformation transform);
    @Invoker("setInterpolationDuration") void zb$interpolateFor(int ticks);
    @Invoker("setStartInterpolation") void zb$interpolateFrom(int tick);
    @Invoker("setTeleportDuration") void zb$teleportDuration(int ticks);
    @Invoker("setViewRange") void zb$viewRange(float value);
    @Invoker("setDisplayWidth") void zb$width(float value);
    @Invoker("setDisplayHeight") void zb$height(float value);
}
