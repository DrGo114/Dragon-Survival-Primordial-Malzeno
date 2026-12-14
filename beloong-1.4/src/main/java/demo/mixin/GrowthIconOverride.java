package demo.mixin;
import demo.FormIds;

import by.dragonsurvivalteam.dragonsurvival.common.codecs.StageResources;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 只覆盖爵银龙两套形态的成长图标，避免整份 stage_resources 覆盖掉其他龙种。 */
@Mixin(value=StageResources.class, remap=false)
public abstract class GrowthIconOverride {
    @Inject(method="getGrowthIcon", at=@At("HEAD"), cancellable=true, remap=false)
    private static void mzGrowthIcon(Holder<DragonSpecies> species,ResourceKey<DragonStage> stage,CallbackInfoReturnable<StageResources.GrowthIcon> cir){
        String id=species.unwrapKey().map(k->k.location().toString()).orElse("");
        String path=switch(id){
            case FormIds.PRIMORDIAL -> "malzeno:textures/gui/portraits/primordial_face.png";
            case FormIds.MAIDEN -> "malzeno:textures/gui/portraits/maiden_face.png";
            default -> null;
        };
        if(path==null)return;
        var loc=ResourceLocation.parse(path);
        cir.setReturnValue(new StageResources.GrowthIcon(loc,loc));
    }
}
