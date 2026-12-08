package zb.pl.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BlockDisplayEntity.class)
public interface DisplayBlock {
    @Invoker("setBlockState") void zb$state(BlockState state);
}
