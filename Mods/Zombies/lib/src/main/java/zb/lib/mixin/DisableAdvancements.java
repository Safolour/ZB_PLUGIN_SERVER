package zb.lib.mixin;

import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.PlayerAdvancementTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancementTracker.class)
abstract class DisableAdvancements {
    @Inject(method = "grantCriterion", at = @At("HEAD"), cancellable = true)
    private void zombies$disable(AdvancementEntry advancement, String criterion, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(false);
    }
}
