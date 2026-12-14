package demo.mixin;

import demo.FormIds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.widget.ExtendedButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "by.dragonsurvivalteam.dragonsurvival.client.gui.screens.DragonSpeciesScreen$3", remap = false)
abstract class SpeciesBodyInfo {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void malzeno$renderBodyInformation(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                                CallbackInfo callback) {
        var client = Minecraft.getInstance();
        String species = FormIds.species(client.player);
        if (!FormIds.owns(species)) return;
        var button = (ExtendedButton) (Object) this;
        String body = FormIds.body(species).replace(':', '.');
        var description = Component.translatable("dragon_body." + body + ".desc");
        int width = button.getWidth() + 24;
        var lines = client.font.split(description, width);
        int x = button.getX();
        int y = button.getY() + Math.max(0, (button.getHeight() - lines.size() * 9) / 2);
        for (var line : lines) {
            graphics.drawString(client.font, line, x, y, button.getFGColor(), false);
            y += 9;
        }
        callback.cancel();
    }
}
