package demo.mixin;

import demo.TaczCompat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TaCZ 无备弹时，若平衡值足够，放行换弹请求，由 GunReloadEvent 接管代偿。 */
@Pseudo
@Mixin(targets="com.tacz.guns.api.item.gun.AbstractGunItem", remap=false)
public abstract class TaczBalanceReload {
    @Inject(method="canReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
            at=@At("RETURN"), cancellable=true, require=0)
    private void mzBalanceCanReload(LivingEntity entity, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) return;
        if (entity instanceof Player player && TaczCompat.canAttemptBalanceReload(player, stack)) {
            cir.setReturnValue(true);
        }
    }
}
