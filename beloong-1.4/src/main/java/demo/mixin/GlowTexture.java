package demo.mixin;
import demo.FormIds;

import demo.Assets;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 发光层首选路径：DragonSkins.getGlowTexture。 */
@Mixin(value=by.dragonsurvivalteam.dragonsurvival.client.skins.DragonSkins.class,remap=false)
public class GlowTexture {
    @Inject(method="getGlowTexture",at=@At("HEAD"),cancellable=true,remap=false)
    private static void mzGlow(Player p,ResourceKey<?> stage,CallbackInfoReturnable<ResourceLocation> out){
        if(p==null)return;
        var h=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p);
        if(h==null||!h.isDragon())return;
        if(!FormIds.owns(h.speciesId()))return;
        if(!FormIds.PRIMORDIAL.equals(h.speciesId().toString()))return;
        String path=null;
        if(p.hasEffect(Assets.BLOOD))path="malzeno_blooderosion";
        else if(p.hasEffect(Assets.AMALA))path="malzeno_amala";
        if(path==null)return;
        out.setReturnValue(ResourceLocation.fromNamespaceAndPath("malzeno","textures/dragon/"+path+"_glow.png"));
    }
}