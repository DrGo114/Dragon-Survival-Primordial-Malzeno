package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.screens.dragon_editor.DragonEditorScreen;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.SkinLayer;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.objects.SkinPreset;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import demo.FormIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DragonEditorScreen.class, remap = false)
abstract class BeloongEditorLayers {
    @Shadow public Holder<DragonSpecies> species;
    @Shadow public Holder<DragonStage> stage;
    @Shadow public SkinPreset preset;

    @Inject(method = "init", at = @At("HEAD"))
    private void malzeno$initializeBaseSlot(CallbackInfo callback) {
        if (species == null || stage == null || preset == null) return;
        String id = species.unwrapKey().map(key -> key.location().toString()).orElse("");
        if (!FormIds.owns(id)) return;

        String part = FormIds.skinPart(id);
        var model = ResourceLocation.fromNamespaceAndPath("malzeno", part);
        if (!model.equals(preset.getModel())) preset.initDefaults(species, model);
        stage.unwrapKey().ifPresent(key -> {
            var customization = preset.get(key).get();
            var base = customization.layerSettings.get(SkinLayer.BASE);
            if (base != null && !part.equals(base.get().partKey)) {
                base.get().partKey = part;
                base.get().isModified = false;
            }
        });
    }

    @Redirect(method = "init", require = 2, at = @At(value = "INVOKE",
        target = "Lby/dragonsurvivalteam/dragonsurvival/client/skin_editor_system/SkinLayer;values()[Lby/dragonsurvivalteam/dragonsurvival/client/skin_editor_system/SkinLayer;"))
    private SkinLayer[] malzeno$colorSlot() {
        boolean owned = species != null && species.unwrapKey().map(key -> FormIds.owns(key.location())).orElse(false);
        return owned ? new SkinLayer[] { SkinLayer.BASE } : SkinLayer.values();
    }
}
