package demo;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** 第三人称：给镜头加一点俯角，等效于把机位抬高一点，能看到更多身体。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class CameraTilt {
    @SubscribeEvent public static void angles(ViewportEvent.ComputeCameraAngles event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.options.getCameraType().isFirstPerson())return;
        var h=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(mc.player);
        if(h==null||!h.isDragon()||!h.speciesId().getNamespace().equals("malzeno"))return;
        double add=ClientOffsets.pitch();
        if(add==0)return;
        event.setPitch((float)(event.getPitch()+add));
    }
}
