package demo.mixin;
import demo.FormIds;
import demo.Assets;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.*;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DragonGlowLayerRenderer.class,remap=false)
abstract class FormGlow {
    @Shadow @Final private GeoEntityRenderer<DragonEntity> renderer;
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lby/dragonsurvivalteam/dragonsurvival/common/entity/DragonEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",at=@At("HEAD"),cancellable=true)
    private void draw(PoseStack pose,DragonEntity entity,BakedGeoModel model,RenderType base,MultiBufferSource buffers,VertexConsumer ignored,float tick,int light,int overlay,CallbackInfo ci) {
        var player=entity.getPlayer();
        if(player==null || !(renderer instanceof DragonRenderer dragon)) return;
        var state=DragonStateProvider.getData(player);
        if(!state.isDragon() || !state.speciesId().toString().equals(FormIds.PRIMORDIAL)) return;
        String form=player.hasEffect(Assets.BLOOD)?"blooderosion":player.hasEffect(Assets.AMALA)?"amala":null;
        if(form==null) return;
        ci.cancel();
        if(player.isInvisible()) return;
        var type=RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath("malzeno","textures/dragon/malzeno_"+form+"_glow.png"));
        dragon.actuallyRender(pose,entity,model,type,buffers,buffers.getBuffer(type),true,tick,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,-1);
    }
}
