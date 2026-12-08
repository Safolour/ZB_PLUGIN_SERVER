package zb.pl.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zb.pl.Zombies;

@Mixin(PlayerEntity.class)
abstract class PlayerHealthMixin extends LivingEntity {
    protected PlayerHealthMixin(EntityType<? extends LivingEntity> type, World world) { super(type, world); }

    @Inject(method = "applyDamage", at = @At("HEAD"), cancellable = true)
    private void zb$routeAcceptedDamage(ServerWorld world, DamageSource source, float amount, CallbackInfo ci) {
        var map = Zombies.map();
        if (map != null && (Object) this instanceof ServerPlayerEntity player
                && !player.isInvulnerableTo(world, source) && map.acceptNativeDamage(player, source, amount)) ci.cancel();
    }
}
