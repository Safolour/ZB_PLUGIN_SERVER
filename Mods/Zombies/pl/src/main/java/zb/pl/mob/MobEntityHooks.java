package zb.pl.mob;

/** Narrow hooks for vanilla entity behavior that the game rules intentionally override. */
public interface MobEntityHooks {
    void zb$withoutNativeKnockback(Runnable hit);
}
