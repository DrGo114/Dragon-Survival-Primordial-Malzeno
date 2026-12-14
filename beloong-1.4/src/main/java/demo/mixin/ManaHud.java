package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.hud.MagicHUD;
import demo.HudV2;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MagicHUD.class, remap = false)
abstract class ManaHud {
    // Dragon Survival 2.0.74 uses this private draw helper only for mana cells.
    @Inject(method = "blit(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;IIIFFFF)V",
        at = @At("HEAD"), cancellable = true)
    private static void malzeno$hideManaCells(GuiGraphics graphics, ResourceLocation texture,
            int x, int y, int size, float alpha, float red, float green, float blue, CallbackInfo callback) {
        if (HudV2.replacesManaBar()) callback.cancel();
    }

    @Redirect(method = "render", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Lby/dragonsurvivalteam/dragonsurvival/client/gui/hud/MagicHUD;showManaText:Z"))
    private static boolean malzeno$showManaText() {
        return MagicHUD.showManaText && !HudV2.replacesManaBar();
    }
}
