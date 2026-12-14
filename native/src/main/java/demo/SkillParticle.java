package demo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.particle.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class SkillParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    /** 多套贴图共用一个粒子类型时的起始帧索引；-1 表示按名字自带的单套。 */
    private int base=-1;
    /** 变身序列类粒子：按技能年龄查帧表，而不是按粒子寿命均分。 */
    private String seqKind=null;
    private String landingKind=null;
    /** 跟随的实体 id（变身特效）；-1 表示不跟随。 */
    private int followId=-1;
    private double lift=0;
    private static final float SEQ_SPEED=2.5f;
    /** 落地冲击：每 tick 一帧，播放完即消失。 */
    static final java.util.Map<String,Integer> LANDING=java.util.Map.of("landing_girl",8,"landing_dragon",12);
    static final java.util.Map<String,int[]> SEQ_TICKS=java.util.Map.of(
        "amala_convergence",new int[]{10,16,22,28,34,39,43,47,50,52,54,55,56,58,60,63,66,70,74},
        "blood_bat_swarm",new int[]{10,16,22,28,34,39,43,47,50,52,54,55,56,58,60,63,66,70,74});

    private SkillParticle(ClientLevel level,double x,double y,double z,double vx,double vy,double vz,
                          SpriteSet sprites,String kind,float rollDeg,boolean multi){
        super(level,x,y,z);
        this.sprites=sprites;
        boolean landing=LANDING.containsKey(kind);
        boolean seq=SEQ_TICKS.containsKey(kind);
        if(landing){xd=0;yd=0;zd=0;lifetime=LANDING.get(kind);quadSize=kind.equals("landing_dragon")?9.6f:5.6f;landingKind=kind;}
        if(seq) setFollow(kind);
        // 刀光要定在原地(它自己带朝向)，其他粒子(剑气等)必须保留初速度才飞得出去
        if(multi){xd=0;yd=0;zd=0;}else{xd=vx;yd=vy;zd=vz;}
        friction=1;hasPhysics=false;
        // 变身序列：身份固定、不跟随粒子自身速度；施法者 id 由 vx 带过来
        if(seq){xd=0;yd=0;zd=0;followId=(int)vx;lift=vy;}
        seqKind=seq?kind:null;
        lifetime=landing?LANDING.get(kind):seq?26:kind.contains("thrust")?4:kind.contains("slash")?5:kind.equals("moon_sword")?11:kind.equals("blood_sonic_boom")?13:6;
        quadSize=seq?5.5f:kind.contains("slash")?4.8f:kind.contains("thrust")?3.6f:kind.equals("sunset_slash")?3.6f:2f;
        quadSize*=bodyScale(seq?followId:-1);
        roll=oRoll=(float)Math.toRadians(rollDeg);
        if(multi){
            int idx=Assets.SLASH_TEX_ORDER.indexOf(kind);
            base=(idx<0?0:idx)*8;
            setSprite(sprites.get(base,Assets.SLASH_TEX_ORDER.size()*8));
        }else{
            setSpriteFromAge(sprites);
        }
    }

    private SkillParticle(ClientLevel level,double x,double y,double z,double vx,double vy,double vz,SpriteSet sprites,String kind){
        this(level,x,y,z,vx,vy,vz,sprites,kind,0f,false);
    }

    /** 带跟随目标的构造：owner 为施法者实体 id。 */
    private SkillParticle(ClientLevel level,double x,double y,double z,SpriteSet sprites,String kind,int owner){
        this(level,x,y,z,0,0,0,sprites,kind,0f,false);
        followId=owner;
    }

    private void setFollow(String kind){ seqKind=kind; }

    private static float bodyScale(int followId){
        var mc=Minecraft.getInstance();
        Entity e=null;
        if(followId>=0&&mc.level!=null)e=mc.level.getEntity(followId);
        if(e==null)e=mc.player;
        if(e==null)return 1f;
        return Math.max(.55f,Math.min(2.5f,e.getBbHeight()/2.4f));
    }

    @Override public void tick(){
        super.tick();
        if(landingKind!=null){
            int n=LANDING.get(landingKind);
            setSprite(sprites.get(Math.min(age,n-1),n));
            return;
        }
        if(seqKind!=null){
            int[] table=SEQ_TICKS.get(seqKind);
            // 跟随施法者胸口（第 10 tick 生成，按 2.5 倍速推进）
            if(followId>=0){
                var e=level.getEntity(followId);
                if(e!=null) setPos(e.getX(),Malzeno.chestY(e)+lift,e.getZ());
            }
            int skillAge=10+Math.round(age*SEQ_SPEED);
            int idx=0;
            for(int i=0;i<table.length;i++) if(table[i]<=skillAge) idx=i;
            setSprite(sprites.get(idx,table.length));
            return;
        }
        if(base>=0){
            int f=Math.min(7,(int)(age/(float)Math.max(1,lifetime)*8));
            setSprite(sprites.get(base+f,Assets.SLASH_TEX_ORDER.size()*8));
        }else setSpriteFromAge(sprites);
    }

    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public int getLightColor(float delta){return 0xF000F0;}

    @SubscribeEvent public static void register(RegisterParticleProvidersEvent event){
        Assets.sprites.forEach((name,type)->event.registerSpriteSet(type.get(),
            sprites->(opts,level,x,y,z,vx,vy,vz)->new SkillParticle(level,x,y,z,vx,vy,vz,sprites,name)));
        event.registerSpriteSet(Assets.convergence(),
            sprites->(opts,level,x,y,z,vx,vy,vz)->new SkillParticle(level,x,y,z,sprites,opts.kind(),opts.owner()));
        event.registerSpriteSet(Assets.SLASH_FX.get(),
            sprites->(opts,level,x,y,z,vx,vy,vz)->new SkillParticle(level,x,y,z,vx,vy,vz,sprites,opts.tex(),opts.roll(),true));
    }
}
