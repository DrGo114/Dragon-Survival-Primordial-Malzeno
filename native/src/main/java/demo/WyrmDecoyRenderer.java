package demo;

import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

public final class WyrmDecoyRenderer extends GeoEntityRenderer<WyrmDecoy> {
    public WyrmDecoyRenderer(EntityRendererProvider.Context context){
        super(context,new GeoModel<WyrmDecoy>(){
            public ResourceLocation getModelResource(WyrmDecoy d){return ResourceLocation.parse("malzeno:geo/primordial.geo.json");}
            public ResourceLocation getTextureResource(WyrmDecoy d){return ResourceLocation.parse("malzeno:textures/dragon/primordial.png");}
            public ResourceLocation getAnimationResource(WyrmDecoy d){return ResourceLocation.parse("malzeno:animations/primordial.json");}
        });
        withScale(.7f);
        shadowRadius=0;
    }
    @Override public RenderType getRenderType(WyrmDecoy d,ResourceLocation texture,MultiBufferSource buffers,float tick){
        return RenderType.entityTranslucent(texture);
    }
    @Override public Color getRenderColor(WyrmDecoy d,float tick,int light){
        return Color.ofRGBA(155,222,255,110);
    }
}
