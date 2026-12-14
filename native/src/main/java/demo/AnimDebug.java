package demo;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;


/** 临时调试：把 DS 能力动画槽位变化写到文件，绕开 stdout 抓不到的问题。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class AnimDebug {

    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){ Diag.setEnabled(false); }

    private static String lastSeen="<init>";
    private static int hb;


    // —— Skill1 专项采样：只有 Skill1_HeartStab_* 进槽才开窗口，投掷等技能不产生任何行 ——
    private static boolean tracing;
    private static int traceStart, traceCast, traceLeft;

    public static void log(String s){ Diag.log("[MZ] "+s); }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event){
        if(!Diag.enabled()){tracing=false;lastSeen="<init>";hb=0;return;}
        hb++;
        if(hb%200==0){
            try{
                var mc=Minecraft.getInstance();
                Object d=mc.player==null?null:by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer.getDragon(mc.player);
                log("心跳 player="+(mc.player!=null)+" dragon="+(d!=null)+" last="+lastSeen);
            }catch(Throwable t){ log("心跳异常 "+t); }
        }
        try{
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            Object dragon=by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer.getDragon(mc.player);
            if(dragon==null)return;
            Object pair=fld(dragon,"currentAbilityAnimation");
            String now="<空>";
            if(pair!=null){
                Object anim=fld(pair,"first");
                if(anim!=null){
                    Object layer=fld(anim,"layer");
                    String ln=layer==null?"?":layer.toString();
                    int dot=ln.lastIndexOf('.'); if(dot>=0)ln=ln.substring(dot+1);
                    now=fld(anim,"animationKey")+"/"+ln;
                }
            }
            if(!now.equals(lastSeen)){
                log("slot "+lastSeen+" -> "+now
                    +" ground="+mc.player.onGround()
                    +" begun="+fld(dragon,"begunPlayingAbilityAnimation"));
                // 只有 Skill1 开启逐 tick 采样
                if(now.startsWith("Skill1_HeartStab_")){
                    tracing=true; traceStart=mc.player.tickCount; traceLeft=40; traceCast++;
                    log("=== 采样开始 #"+traceCast+" "+now+" ===");
                }
                lastSeen=now;
            }
            traceSlotLast=now;
            // 骨骼采样交给渲染阶段（tick 阶段骨骼缓存是空的）
        }catch(Throwable t){ if(hb%100==0) log("tick异常 "+t); }
    }

    private static String traceSlotLast="<空>";

    /** 渲染阶段采样：这时骨骼缓存才是本帧的数值。 */
    @SubscribeEvent public static void afterEntities(net.neoforged.neoforge.client.event.RenderLevelStageEvent event){
        if(!Diag.enabled()||!tracing||traceLeft<=0)return;
        if(event.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        try{
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            Object dragon=by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer.getDragon(mc.player);
            traceTick(mc,dragon,traceSlotLast);
            traceLeft--;
        }catch(Throwable t){ log("render采样异常 "+t); }
    }

    private static void traceTick(Minecraft mc,Object dragon,String slot){
        int t=mc.player.tickCount-traceStart;
        String wing="-",pos="-";
        try{
            var q=by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer.getBoneRotationOrNull(mc.player,"wing_left");
            if(q!=null)wing=String.format("%.1f,%.1f,%.1f",q.x(),q.y(),q.z());
        }catch(Throwable ignore){}
        try{
            var v=by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer.getBonePositionOrNull(mc.player,"wing_left");
            if(v!=null)pos=String.format("%.2f,%.2f,%.2f",v.x,v.y,v.z);
        }catch(Throwable ignore){}
        log("[T] #"+traceCast+" t="+t+" slot="+slot+" begun="+fld(dragon,"begunPlayingAbilityAnimation")
            +" wingRot="+wing+" wingPos="+pos);
        if(traceLeft<=1) log("=== 采样结束 #"+traceCast+" ===");
    }

    @SubscribeEvent public static void register(RegisterClientCommandsEvent event){
        event.getDispatcher().register(Commands.literal("mz_anim").executes(ctx->{
            StringBuilder sb=new StringBuilder();
            try{ dump(sb); }catch(Throwable t){ sb.append("\n兜底异常: ").append(t); }
            ctx.getSource().sendSuccess(()->Component.literal(sb.toString()),false);
            log("[指令]"+sb);
            return 1;
        }));
    }

    static void dump(StringBuilder sb) throws Exception {
        Minecraft mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null){sb.append("玩家为空");return;}
        Object dragon=by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer.getDragon(p);
        if(dragon==null){sb.append("dragon=null");return;}
        Object pair=fld(dragon,"currentAbilityAnimation");
        sb.append("\n槽: ").append(pair==null?"空":String.valueOf(fld(fld(pair,"first"),"animationKey")));
        sb.append("\n层: ").append(pair==null?"-":String.valueOf(fld(fld(pair,"first"),"layer")));
        sb.append("\nbegun=").append(fld(dragon,"begunPlayingAbilityAnimation"));
        sb.append("  neckLocked=").append(fld(dragon,"neckLocked"));
        sb.append("\n onGround=").append(p.onGround()).append(" fallFlying=").append(p.isFallFlying());
    }

    static Object fld(Object o,String name){
        if(o==null)return null;
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass()){
            try{ var f=c.getDeclaredField(name); f.setAccessible(true); return f.get(o); }
            catch(Throwable ignore){}
        }
        return null;
    }
}
