package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.StageResources;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStages;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 临时探针：记录客户端卡顿与成长图标来源。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class SwitchProbe {
    private static long last=System.nanoTime();
    private static long lastIcon=0;

    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(!Diag.enabled()){last=0;lastIcon=0;return;}
        long now=System.nanoTime();
        long ms=(now-last)/1_000_000L;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(last!=0&&ms>=80&&p!=null){
            try{
                var h=DragonStateProvider.getData(p);
                double visual=-1;try{var f=h.getClass().getDeclaredField("visualGrowth");f.setAccessible(true);visual=f.getDouble(h);}catch(Throwable ignored){}
                if(Diag.enabled()) Diag.log("[MZPROBE] gap="+ms+"ms species="+h.speciesId()+" growth="+h.getGrowth()+" visual="+visual+" scale="+p.getScale()+" height="+p.getBbHeight());
            }catch(Throwable t){
                if(Diag.enabled()) Diag.log("[MZPROBE] gap="+ms+"ms player");
            }
        }
        last=now;
        if(p==null||mc.level==null)return;
        if(now-lastIcon<5_000_000_000L)return;
        lastIcon=now;
        try{
            var h=DragonStateProvider.getData(p);
            if(!h.isDragon())return;
            var key=DragonStages.key(h.stageId());
            var icon=StageResources.getGrowthIcon(h.species(),key);
            if(Diag.enabled()) Diag.log("[MZPROBE] icon species="+h.speciesId()+" stage="+h.stageId()+" icon="+icon.icon()+" hover="+icon.hoverIcon());
        }catch(Throwable t){
            if(Diag.enabled()) Diag.log("[MZPROBE] icon error "+t);
        }
    }
}
