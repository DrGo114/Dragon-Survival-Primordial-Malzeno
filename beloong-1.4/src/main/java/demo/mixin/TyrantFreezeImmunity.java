package demo.mixin;

import demo.Passives;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class TyrantFreezeImmunity {
    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void malzeno$preventFreezing(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof Player player && Passives.isMalzeno(player)) callback.setReturnValue(false);
    }
}
