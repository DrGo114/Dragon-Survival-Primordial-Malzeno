package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.AltarTypeButton;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.UnlockableBehavior;
import demo.FormIds;
import demo.LocalizedTooltips;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = AltarTypeButton.class, remap = false)
abstract class AltarText {
    private static final ResourceLocation GRAY_BADGE = ResourceLocation.parse(
        "malzeno:textures/altar/primordial_badge_gray.png");
    private static final ResourceLocation COLOR_BADGE = ResourceLocation.parse(
        "malzeno:textures/altar/primordial_badge.png");

    @Shadow @Final public UnlockableBehavior.SpeciesEntry speciesEntry;
    @Shadow public abstract boolean isHovered();

    @ModifyArgs(method = "renderWidget", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private void malzeno$altarBadge(Args arguments) {
        if (speciesEntry.species().unwrapKey().map(key -> FormIds.PRIMORDIAL.equals(key.location().toString())).orElse(false)) {
            arguments.set(0, isHovered() ? COLOR_BADGE : GRAY_BADGE);
        }
    }

    @Redirect(method = "handleTooltip", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent malzeno$description(String key, Object[] args) {
        return LocalizedTooltips.component(key, args);
    }
}
