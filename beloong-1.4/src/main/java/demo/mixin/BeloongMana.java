package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.handlers.magic.ManaHandler;
import demo.FormIds;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ManaHandler.class, remap = false)
abstract class BeloongMana {
    @Inject(method = {"getMaxMana", "getRawMaxMana"}, at = @At("HEAD"), cancellable = true, require = 2)
    private static void malzeno$fixedCap(Player player, CallbackInfoReturnable<Float> result) {
        if (FormIds.owns(player)) result.setReturnValue(1f);
    }

    @Inject(method = "replenishMana", at = @At("HEAD"), cancellable = true)
    private static void malzeno$skipManaRegen(Player player, float amount, CallbackInfo callback) {
        if (FormIds.owns(player)) callback.cancel();
    }
}
