package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.items.DragonSoulItem;
import demo.CreativeTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemRenderer.class, remap = false)
abstract class DragonSoulCrest {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void malzeno$crest(ItemStack stack, Level level, LivingEntity entity, int seed,
                               CallbackInfoReturnable<BakedModel> result) {
        if (!(stack.getItem() instanceof DragonSoulItem)
            || !CreativeTabs.CREST_ICON.equals(stack.get(DataComponents.CUSTOM_MODEL_DATA))) return;
        var client = Minecraft.getInstance();
        var model = client.getModelManager().getModel(ModelResourceLocation.standalone(
            ResourceLocation.parse("malzeno:item/dragon_crest")));
        if (model != client.getModelManager().getMissingModel()) result.setReturnValue(model);
    }
}
