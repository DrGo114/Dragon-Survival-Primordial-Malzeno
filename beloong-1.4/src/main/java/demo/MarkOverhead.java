package demo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;

/** 被挂上残日/皎月印记的生物，头顶显示对应图标。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class MarkOverhead {
    private static final ResourceLocation SUN=ResourceLocation.fromNamespaceAndPath("malzeno","textures/mob_effect/sun_mark.png");
    private static final ResourceLocation MOON=ResourceLocation.fromNamespaceAndPath("malzeno","textures/mob_effect/moon_mark.png");

    @SuppressWarnings("rawtypes")
    @SubscribeEvent public static void onPost(RenderLivingEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity le))return;
        ResourceLocation tex=null;
        if(le.hasEffect(Assets.SUN_MARK))tex=SUN;
        else if(le.hasEffect(Assets.MOON_MARK))tex=MOON;
        if(tex==null)return;
        Minecraft mc=Minecraft.getInstance();
        if(le==mc.player&&mc.options.getCameraType().isFirstPerson())return;
        PoseStack pose=event.getPoseStack();
        MultiBufferSource buffers=event.getMultiBufferSource();
        float h=le.getBbHeight();
        float s=0.78f;
        pose.pushPose();
        pose.translate(0,h+0.95,0);
        // 面向镜头
        pose.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().getXRot()));
        Matrix4f m=pose.last().pose();
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
        int light=0xF000F0;
        vc.addVertex(m,-s,-s,0).setColor(255,255,255,235).setUv(0,1).setUv1(0,10).setLight(light).setNormal(0,0,1);
        vc.addVertex(m,-s, s,0).setColor(255,255,255,235).setUv(0,0).setUv1(0,10).setLight(light).setNormal(0,0,1);
        vc.addVertex(m, s, s,0).setColor(255,255,255,235).setUv(1,0).setUv1(0,10).setLight(light).setNormal(0,0,1);
        vc.addVertex(m, s,-s,0).setColor(255,255,255,235).setUv(1,1).setUv1(0,10).setLight(light).setNormal(0,0,1);
        pose.popPose();
    }
}
