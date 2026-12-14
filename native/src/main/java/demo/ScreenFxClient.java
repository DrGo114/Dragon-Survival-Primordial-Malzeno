package demo;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** 黑白冲击帧 + 屏幕压暗（平铺 / 中心留亮两种）。全部本地。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class ScreenFxClient {
    private static long impactStart=0;
    private static int impactVariant=0;
    private static long darkStart=0,darkEnd=0;
    private static boolean vignette=false;
    private static final ResourceLocation VIGNETTE=
        ResourceLocation.fromNamespaceAndPath("malzeno","textures/gui/hud2/vignette.png");

    static void accept(ScreenFx p){
        switch(p.kind()){
            case 0->{impactStart=System.currentTimeMillis();impactVariant=p.variant();}
            case 1->{long now=System.currentTimeMillis();darkStart=now;darkEnd=now+p.ticks()*50L;vignette=false;}
            case 5->{long now=System.currentTimeMillis();darkStart=now;darkEnd=now+p.ticks()*50L;vignette=true;}
            case 2->{darkStart=0;darkEnd=0;}
            case 3->SuperCamera.active=true;
            case 4->SuperCamera.active=false;
        }
    }

    @SubscribeEvent static void render(RenderGuiEvent.Post e){
        var g=e.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();
        long now=System.currentTimeMillis();
        if(now<darkEnd&&darkEnd>darkStart){
            long in=now-darkStart,out=darkEnd-now;
            float a=Math.min(1f,Math.min(in/200f,out/200f));
            if(a>0.01f){
                if(vignette){
                    // 纹理自带径向 alpha：中心留亮，边缘压暗
                    g.blit(VIGNETTE,0,0,w,h,0,0,256,256,256,256);
                }else{
                    g.fill(0,0,w,h,((int)(a*0.55f*255)<<24));
                }
            }
        }
        if(impactStart>0){
            long dt=now-impactStart;
            if(dt>130){impactStart=0;}
            else{
                int idx=dt<65?1:2;
                var loc=ResourceLocation.fromNamespaceAndPath("malzeno",
                    "textures/vfx/vfx_impact_frame/rgba/f"+String.format("%02d",idx)+".png");
                var pose=g.pose();
                pose.pushPose();
                float aspect=1920f/1080f;
                int dw=w,dh=(int)(w/aspect);
                if(dh<h){dh=h;dw=(int)(h*aspect);}
                g.blit(loc,(w-dw)/2,(h-dh)/2,dw,dh,0,0,1920,1080,1920,1080);
                pose.popPose();
            }
        }
    }
}
