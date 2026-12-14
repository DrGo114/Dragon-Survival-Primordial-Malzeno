package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.models.DragonModel;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.DragonEditorHandler;
import by.dragonsurvivalteam.dragonsurvival.client.skin_editor_system.SkinLayer;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import demo.Assets;
import demo.FormIds;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonModel.class, remap = false)
abstract class StateTexture {
    private static final String METHOD = "getTextureResource(Lby/dragonsurvivalteam/dragonsurvival/common/entity/DragonEntity;)Lnet/minecraft/resources/ResourceLocation;";
    private static final ResourceLocation BLOOD = ResourceLocation.parse("malzeno:textures/dragon/malzeno_blooderosion.png");
    private static final ResourceLocation AMALA = ResourceLocation.parse("malzeno:textures/dragon/malzeno_amala.png");

    @Inject(method = METHOD, at = @At("HEAD"), cancellable = true)
    private void malzeno$chooseBaseTexture(DragonEntity dragon, CallbackInfoReturnable<ResourceLocation> result) {
        var player = dragon.getPlayer();
        String species = FormIds.species(player);
        if (!FormIds.owns(species)) return;

        if (FormIds.PRIMORDIAL.equals(species)) {
            if (player.hasEffect(Assets.BLOOD)) {
                result.setReturnValue(BLOOD);
                return;
            }
            if (player.hasEffect(Assets.AMALA)) {
                result.setReturnValue(AMALA);
                return;
            }
        }

        var state = DragonStateProvider.getData(player);
        String part = FormIds.skinPart(species);
        var skinData = state.getSkinData();
        var preset = state.getCurrentSkinPreset();
        if (skinData.renderCustomSkin && !skinData.blankSkin && preset != null
                && state.getModel().equals(preset.getModel())) {
            var customization = state.getCurrentStageCustomization();
            var base = customization.layerSettings.get(SkinLayer.BASE);
            if (!customization.defaultSkin && base != null
                    && base.get().isModified && part.equals(base.get().partKey)) return;
        }
        result.setReturnValue(FormIds.baseTexture(species));
    }

    @Inject(method = METHOD, at = @At("RETURN"), cancellable = true)
    private void malzeno$useBaseUntilCustomTextureIsReady(DragonEntity dragon, CallbackInfoReturnable<ResourceLocation> result) {
        var player = dragon.getPlayer();
        String species = FormIds.species(player);
        if (!FormIds.owns(species)) return;

        var state = DragonStateProvider.getData(player);
        var texture = result.getReturnValue();
        if (texture != null && texture.equals(DragonModel.dynamicTexture(player, state, false))
                && DragonEditorHandler.hasGeneratedSkinTexture(texture)) return;
        if (!BLOOD.equals(texture) && !AMALA.equals(texture)) result.setReturnValue(FormIds.baseTexture(species));
    }
}
