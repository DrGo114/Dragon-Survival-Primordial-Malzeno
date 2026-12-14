package demo;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** 冲击帧：几 tick 内黑白交替、逐渐透明。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class ImpactFlashClient {
    private static int left,max;

    static void start(int ticks){left=Math.max(1,ticks);max=left;}

    @SubscribeEvent public static void tick(ClientTickEvent.Post e){if(left>0)left--;}

    @SubscribeEvent public static void gui(RenderGuiEvent.Post e){
        if(left<=0)return;
        var mc=Minecraft.getInstance();
        if(mc==null||mc.options.hideGui)return;
        var g=e.getGuiGraphics();
        int idx=max-left;                    // 0 = 第一帧
        boolean white=(idx%2==1);            // 黑白交替
        int alpha=(int)(210f*left/max);
        int color=(alpha<<24)|(white?0xFFFFFF:0x000000);
        g.fill(0,0,g.guiWidth(),g.guiHeight(),color);
    }
}
