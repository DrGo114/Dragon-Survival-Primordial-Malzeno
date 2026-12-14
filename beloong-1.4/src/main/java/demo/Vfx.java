package demo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 超杀特效调度：生成 CbVfx 实体，客户端按 24fps 播序列帧。 */
final class Vfx {
    private static int variant(ServerPlayer p){return Malzeno.state(p).form.equals("blood_erosion")?1:0;}

    /** 能量喷泉：生成在角色正前方的柱状实体，diameter 为直径（格）。 */
    static void geyser(ServerPlayer p,int age,float diameter){
        Vec3 look=p.getLookAngle();Vec3 flat=new Vec3(look.x,0,look.z);
        if(flat.lengthSqr()<1e-4)flat=new Vec3(0,0,1); else flat=flat.normalize();
        Vec3 c=p.position().add(flat.scale(2.5));
        CbVfx.spawn(p,c.x,p.getY(),c.z,CbVfx.GEYSER,variant(p),18,diameter);
    }
    static void cross(ServerPlayer p,int ticks){
        Vec3 c=p.getEyePosition().add(p.getLookAngle().scale(1.1));
        CbVfx.spawn(p,c.x,c.y,c.z,CbVfx.CROSS,variant(p),10,1.8f);
    }
    static void sonic(ServerPlayer p){
        Vec3 c=p.position();
        CbVfx.spawn(p,c.x,c.y+2,c.z,CbVfx.SONIC,variant(p),5,2.4f);
    }
    static void charge(ServerPlayer p){
        Vec3 c=p.position().add(0,p.getEyeHeight()*0.85,0);
        CbVfx.spawn(p,c.x,c.y,c.z,CbVfx.CHARGE,variant(p),24,4.5f);
    }
    /** 蓄力期外溢的火花与光晕（单帧贴图，随机散布）。 */
    static void sparks(ServerPlayer p,int count){
        var rnd=p.getRandom();
        for(int i=0;i<count;i++){
            double a=rnd.nextDouble()*Math.PI*2,r=1.5+rnd.nextDouble()*1.8,h=1.2+rnd.nextDouble()*3.2;
            Vec3 c=p.position().add(Math.cos(a)*r,h,Math.sin(a)*r);
            int kind=rnd.nextBoolean()?CbVfx.SPARK:CbVfx.GLOW;
            CbVfx.spawn(p,c.x,c.y,c.z,kind,variant(p),6,rnd.nextBoolean()?0.35f:0.6f);
        }
    }
    static void impact(ServerPlayer p){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new ScreenFx(0,0,variant(p)));
    }
    static void dark(ServerPlayer p,int ticks){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new ScreenFx(1,ticks,0));
    }
    static void camera(ServerPlayer p,boolean on){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new ScreenFx(on?3:4,0,0));
    }
    static void darkVignette(ServerPlayer p,int ticks){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new ScreenFx(5,ticks,0));
    }
    /** 变身期持续粒子：血炎向外喷电弧，无垢向内收星点。 */
    static void stream(ServerPlayer p){
        boolean blood=Malzeno.state(p).form.equals("blood_erosion")||p.hasEffect(Assets.BLOOD);
        var rnd=p.getRandom();
        double lift=0;
        Vec3 c=new Vec3(p.getX(),Malzeno.chestY(p)+lift,p.getZ());
        for(int i=0;i<3;i++){
            double a=rnd.nextDouble()*Math.PI*2;
            double r=blood?1.5+rnd.nextDouble()*2.0:4.5+rnd.nextDouble()*3.5;
            double h=(rnd.nextDouble()-0.5)*(blood?2.4:3.6);
            Vec3 pos=c.add(Math.cos(a)*r,h,Math.sin(a)*r);
            Vec3 vel=blood?new Vec3(Math.cos(a)*0.22,0.06,Math.sin(a)*0.22)
                         :new Vec3(-Math.cos(a)*0.30,-0.03,-Math.sin(a)*0.30);
            var e=CbVfx.spawn(p,pos.x,pos.y,pos.z,blood?CbVfx.ARC:CbVfx.SPARK,blood?1:0,blood?10:12,blood?0.75f:0.32f);
            e.setDeltaMovement(vel);
        }
    }
    /** 变身用的光线/电弧：复用蓄力序列帧，作为贴身 billboard。 */
    static void arcs(net.minecraft.server.level.ServerPlayer p,Vec3 at,int variant){
        CbVfx.spawn(p,at.x,at.y,at.z,CbVfx.CHARGE,variant,22,3.6f);
    }
    static void clearDark(ServerPlayer p){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new ScreenFx(2,0,0));
    }
    /** 核爆主体的球形能量场 + 地面冲击环。 */
    static void nukeBurst(ServerPlayer p,double x,double y,double z){
        CbVfx.spawn(p,x,y,z,CbVfx.NUKE,variant(p),34,30f);
    }

    /** 崩山破血形态：自家血气音波贴图拉成长条，沿视线贯穿。 */
    static void sonicBeam(ServerPlayer p,double length){
        CbVfx.beam(p,length,1.25f,12);
    }
}
