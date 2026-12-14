package demo.mixin;
import demo.FormIds;

import demo.Assets;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 发光层兜底路径：StageResources.getDefaultSkin(holder, stage, true)。 */
@Mixin(value=by.dragonsurvivalteam.dragonsurvival.common.codecs.StageResources.class,remap=false)
public class GlowDefault {
    @Inject(method="getDefaultSkin",at=@At("HEAD"),cancellable=true,remap=false)
    private static void mzGlowDefault(Holder<?> species,ResourceKey<?> stage,boolean glow,CallbackInfoReturnable<ResourceLocation> out){
        if(!glow)return;
        if(species==null)return;
        String id=species.value()!=null?String.valueOf(species.unwrapKey().map(k->k.location()).orElse(null)):"";
        if(!id.startsWith(FormIds.PRIMORDIAL))return;
        var mc=net.minecraft.client.Minecraft.getInstance();
        Player p=mc.player;
        if(p==null)return;
        String path=null;
        if(p.hasEffect(Assets.BLOOD))path="malzeno_blooderosion";
        else if(p.hasEffect(Assets.AMALA))path="malzeno_amala";
        if(path==null)return;
        out.setReturnValue(ResourceLocation.fromNamespaceAndPath("malzeno","textures/dragon/"+path+"_glow.png"));
    }
}
