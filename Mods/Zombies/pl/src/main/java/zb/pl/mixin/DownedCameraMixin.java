package zb.pl.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.player.DownedCamera;

@Mixin(ServerPlayerEntity.class)
abstract class DownedCameraMixin implements DownedCamera {
    @Unique private Entity zb$camera;

    @Override public void zb$lockCamera(Entity camera) {
        zb$camera = camera;
        ((ServerPlayerEntity) (Object) this).setCameraEntity(camera);
    }

    @Override public void zb$unlockCamera() {
        if (zb$camera == null) return;
        zb$camera = null;
        var player = (ServerPlayerEntity) (Object) this;
        if (!player.isDisconnected()) player.setCameraEntity(null);
    }

    @Override public boolean zb$cameraLocked() { return zb$camera != null; }

    @Inject(method = "setCameraEntity", at = @At("HEAD"), cancellable = true)
    private void zb$keepCamera(Entity camera, CallbackInfo ci) {
        if (zb$camera != null && camera != zb$camera) ci.cancel();
    }
}
