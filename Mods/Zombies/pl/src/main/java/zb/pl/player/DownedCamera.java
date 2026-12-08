package zb.pl.player;

import net.minecraft.entity.Entity;

public interface DownedCamera {
    void zb$lockCamera(Entity camera);
    void zb$unlockCamera();
    boolean zb$cameraLocked();
}
