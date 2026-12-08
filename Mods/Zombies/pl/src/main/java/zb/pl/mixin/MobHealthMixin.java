package zb.pl.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import zb.pl.mob.MobEntityHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zb.pl.Zombies;

@Mixin(LivingEntity.class)
abstract class MobHealthMixin implements MobEntityHooks {
    @Unique private boolean zb$suppressGunKnockback;

    @Override
    public void zb$withoutNativeKnockback(Runnable hit) {
        boolean previous = zb$suppressGunKnockback;
        zb$suppressGunKnockback = true;
        try {
            hit.run();
        } finally {
            zb$suppressGunKnockback = previous;
        }
    }

    @Inject(method = "takeKnockback", at = @At("HEAD"), cancellable = true)
    private void zb$skipNativeGunPush(double strength, double x, double z, CallbackInfo ci) {
        if (zb$suppressGunKnockback) ci.cancel();
    }

    @Inject(method = "canTarget(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void zb$filterMobPlayerTarget(LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (!((Object) this instanceof MobEntity) || !(target instanceof ServerPlayerEntity player)) return;
        var map = Zombies.map();
        if (map != null && !map.allowsMobTarget(player)) result.setReturnValue(false);
    }

}
