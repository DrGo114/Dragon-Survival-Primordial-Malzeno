package demo;

import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 客户端：每 tick 试着把待生成的特效钉到骨骼上，骨骼数据没准备好就下一 tick 再试。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class BoneFxClient {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var level=Minecraft.getInstance().level;
        if(level==null||BoneFx.pending.isEmpty())return;
        int n=BoneFx.pending.size();
        for(int i=0;i<n;i++){
            var q=BoneFx.pending.poll();
            if(q==null)break;
            if(q.tries()>20)continue;
            if(!(level.getEntity(q.entity()) instanceof AbstractClientPlayer player))continue;
            Vec3 pos=null;
            try{pos=DragonRenderer.getBonePositionOrNull(player,q.bone());}catch(Throwable t){}
            if(pos==null){
                BoneFx.pending.add(new BoneFx.Pending(q.entity(),q.tex(),q.bone(),q.roll(),q.tries()+1));
                continue;
            }
            Vec3 look=player.getLookAngle();
            level.addParticle(new SlashFxOptions(q.tex(),q.roll()),
                pos.x,pos.y,pos.z,look.x,look.y,look.z);
        }
    }
}
