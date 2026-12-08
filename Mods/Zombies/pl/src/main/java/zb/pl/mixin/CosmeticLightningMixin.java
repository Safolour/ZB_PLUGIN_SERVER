package zb.pl.mixin;

import net.minecraft.entity.LightningEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningEntity.class)
abstract class CosmeticLightningMixin {
    @Shadow private boolean cosmetic;
    @Unique private int zb$visualAge;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void zb$keepVisualOnly(CallbackInfo callback) {
        var bolt = (LightningEntity) (Object) this;
        if (!cosmetic || !(bolt.getWorld() instanceof ServerWorld)) return;
        if (++zb$visualAge > 40) bolt.discard();
        callback.cancel();
    }
}
