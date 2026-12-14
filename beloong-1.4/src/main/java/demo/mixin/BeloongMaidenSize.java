package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonSizeHandler;
import demo.FormIds;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DragonSizeHandler.class, remap = false)
abstract class BeloongMaidenSize {
    @Redirect(method = {"calculateDimensions", "calculateDragonEyeHeight"}, require = 2,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private static double malzeno$maidenCollisionScale(Player player, Holder<Attribute> attribute) {
        return FormIds.isMaiden(player) ? 1d : player.getAttributeValue(attribute);
    }
}
