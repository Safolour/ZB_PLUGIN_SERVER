package zb.pl.mixin;

import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Updates an authored effect without discarding other effects in the vanilla stack. */
@Mixin(StatusEffectInstance.class)
public interface StatusEffectDuration {
    @Accessor("duration") void zb$setDuration(int duration);
    @Accessor("hiddenEffect") StatusEffectInstance zb$hiddenEffect();
    @Accessor("hiddenEffect") void zb$setHiddenEffect(StatusEffectInstance effect);
}
