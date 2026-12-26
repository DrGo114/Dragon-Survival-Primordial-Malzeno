package demo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public final class FlowHud {
    private static long ring=-1,flash=-1;
    private static float screenX,screenY;
    private static boolean visible;
    private static final ResourceLocation[] FRAMES=new ResourceLocation[4];
    static {
        for(int i=0;i<4;i++) FRAMES[i]=ResourceLocation.parse("malzeno:textures/gui/zanshin_flash_"+i+".png");
    }

    static void receive(VisualSync packet){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || mc.player.getId()!=packet.entity())return;
        ring=-1;
        if(packet.clip().equals("@flow/ring"))ring=mc.level.getGameTime();
        if(packet.clip().equals("@flow/flash")){
            flash=mc.level.getGameTime();
            mc.player.playSound(SoundEvents.TRIDENT_HIT_GROUND,.55f,1.95f);
            mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.65f,1.65f);
        }
    }

    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut e){ring=flash=-1;visible=false;}

    // Project the same chest point as the convergence particles, even in front-facing view.
    @SubscribeEvent static void project(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || (ring<0 && flash<0))return;
        var mc=Minecraft.getInstance();
        visible=false;
        if(mc.player==null || mc.options.getCameraType().isFirstPerson())return;
        var offset=mc.player.getPosition(e.getPartialTick().getGameTimeDeltaPartialTick(false))
            .add(0,Malzeno.chestY(mc.player)-mc.player.getY(),0).subtract(e.getCamera().getPosition());
        var pos=new Vector4f((float)offset.x,(float)offset.y,(float)offset.z,1);
        pos.mul(e.getModelViewMatrix()).mul(e.getProjectionMatrix());
        if(pos.w<=0)return;
        screenX=(1+pos.x/pos.w)*.5f;
        screenY=(1-pos.y/pos.w)*.5f;
        visible=true;
    }

    @SubscribeEvent static void draw(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || (ring<0 && flash<0))return;
        double time=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        if(time-ring>=FlowTiming.TOTAL || time<ring)ring=-1;
        if(time-flash>=4 || time<flash)flash=-1;
        boolean first=mc.options.getCameraType().isFirstPerson();
        if(mc.options.hideGui || (!first&&!visible) || !mc.player.isAlive() || !FormIds.owns(mc.player))return;
        var g=e.getGuiGraphics();
        int x=Math.round(g.guiWidth()*(first?.5f:screenX)), y=Math.round(g.guiHeight()*(first?.5f:screenY));
        if(ring>=0){
            double age=time-ring;
            boolean good=FlowTiming.precise(age);
            circle(g,x,y,14,0xca102436);
            circle(g,x,y,13,good?0xffffe6a1:0xddefffff);
            circle(g,x,y,13+(int)Math.round((FlowTiming.CENTER-age)*3),good?0xffffc559:0xff4be7ff);
        }
        if(flash>=0){
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.blit(FRAMES[(int)(time-flash)],x-38,y-38,76,76,0,0,256,256,256,256);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }

    private static void circle(GuiGraphics g,int x,int y,int r,int color){
        for(int dy=-r;dy<=r;dy++){
            int dx=(int)Math.round(Math.sqrt(r*r-dy*dy));
            int inner=(int)Math.round(Math.sqrt(Math.max(0,(r-1)*(r-1)-dy*dy)));
            g.fill(x-dx,y+dy,x-inner+1,y+dy+1,color);
            g.fill(x+inner,y+dy,x+dx+1,y+dy+1,color);
        }
    }
}
