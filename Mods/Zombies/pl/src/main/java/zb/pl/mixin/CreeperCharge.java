package zb.pl.mixin;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.mob.CreeperEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CreeperEntity.class)
public interface CreeperCharge {
    @Accessor("CHARGED")
    static TrackedData<Boolean> zb$charged() { throw new AssertionError(); }
}
