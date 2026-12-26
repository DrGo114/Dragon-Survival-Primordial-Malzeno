package demo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * 剑气：一张平躺的面片（月牙背面朝飞行方向），沿 XZ 平面飞出去。
 * 贴图是每帧一张独立的 256x256，所以整图取样。
 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public class WaveRenderer extends EntityRenderer<MalzenoWave> {
    /** 龙形态无垢斩击：8 帧。 */
    private static final ResourceLocation[] DRAGON=new ResourceLocation[8];
    /** 龙娘月光剑气：6 帧。 */
    private static final ResourceLocation[] MAIDEN=new ResourceLocation[6];
    static{
        for(int i=0;i<8;i++)DRAGON[i]=ResourceLocation.fromNamespaceAndPath("malzeno","textures/particle/mz_slash_amala_0"+i+".png");
        for(int i=0;i<6;i++)MAIDEN[i]=ResourceLocation.fromNamespaceAndPath("malzeno","textures/particle/moon_sword_0"+i+".png");
    }
    private static ResourceLocation[] frames(MalzenoWave e){return e.kind()==1?MAIDEN:DRAGON;}

    public WaveRenderer(EntityRendererProvider.Context ctx){super(ctx);}

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Assets.DECOY.get(),WyrmDecoyRenderer::new);
        e.registerEntityRenderer(Assets.wave(),WaveRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(MalzenoWave e){
        ResourceLocation[] f=frames(e);
        return f[frame(e,f.length)];
    }

    private static int frame(MalzenoWave e,int count){
        float t=e.maxLife()<=0?0f:e.life()/(float)e.maxLife();
        return Math.min(count-1,Math.max(0,(int)(t*count)));
    }

    @Override public void render(MalzenoWave e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float r=e.radius();
        pose.pushPose();
        // 用同步角度（避免插值抖动），再顺时针补偿 90° 让刃朝前
        pose.mulPose(Axis.YP.rotationDegrees(-e.dirYaw()-90f));
        pose.mulPose(Axis.XP.rotationDegrees(90f));            // 让面片平躺(XZ 平面)
        Matrix4f m=pose.last().pose();
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(e)));
        // 平面内四个角（局部 XY 平面，经上面旋转后落到 XZ）
        vertex(vc,m,-r,-r,0f,0f,0f,light);
        vertex(vc,m,-r, r,0f,0f,1f,light);
        vertex(vc,m, r, r,0f,1f,1f,light);
        vertex(vc,m, r,-r,0f,1f,0f,light);
        pose.popPose();
    }

    private static void vertex(VertexConsumer vc,Matrix4f m,float x,float y,float z,float u,float v,int light){
        vc.addVertex(m,x,y,z).setColor(255,255,255,220).setUv(u,v).setUv1(0,10).setLight(light).setNormal(0,1,0);
    }
}
