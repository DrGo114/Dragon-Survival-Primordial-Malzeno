package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import demo.FormIds;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonAbilityInstance.class, remap = false)
abstract class TyrantMagicImmunity {
    @Inject(method = "hasAbilityDisablingEffect", at = @At("HEAD"), cancellable = true)
    private static void malzeno$ignoreMagicDisabled(Player player, CallbackInfoReturnable<Boolean> result) {
        if (FormIds.owns(player)) result.setReturnValue(false);
    }
}
