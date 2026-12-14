package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import demo.FormIds;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonStateHandler.class, remap = false)
abstract class BeloongMaidenVisualSize {
    @Inject(method = "getVisualScale", at = @At("HEAD"), cancellable = true)
    private void malzeno$maidenRenderScale(Player player, float partialTick, CallbackInfoReturnable<Double> result) {
        var state = (DragonStateHandler) (Object) this;
        if (state.isDragon() && FormIds.MAIDEN.equals(state.speciesId().toString())) result.setReturnValue(1d);
    }
}
