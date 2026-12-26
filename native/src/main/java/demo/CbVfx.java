package demo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 通用超杀特效载体：交叉面片 / 球体 / 横躺环。客户端渲染，服务端只管生成与寿命。 */
public class CbVfx extends Entity {
    // Client-only aim snapshot for the fading trail after the final live frame.
    float tideYaw=Float.NaN, tidePitch;
    public static final int GEYSER=0,CROSS=1,NUKE=2,RING=3,SONIC=4,CHARGE=5,SPARK=6,GLOW=7,ARC=8,
            AIRBURST=9,SPEEDLINE=10,GROUND_RING=11,DIVE_CONE=12,NOSE_CONE=13,HELIX=14,VERTICAL_SLASH=15,SONIC_BEAM=16,TIDE=17,MISOGI=18,ASCENT=19;
    private static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VARIANT=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SCALE=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YOFF=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LENGTH=SynchedEntityData.defineId(CbVfx.class,EntityDataSerializers.FLOAT);

    public CbVfx(EntityType<?> type,Level level){super(type,level);noPhysics=true;}

    public static CbVfx spawn(net.minecraft.server.level.ServerPlayer p,double x,double y,double z,int kind,int variant,int life,float scale){
        return spawn(p.serverLevel(),x,y,z,kind,variant,life,scale*Malzeno.effectScale(p));
    }

    public static CbVfx spawn(Level level,double x,double y,double z,int kind,int variant,int life,float scale){
        CbVfx e=new CbVfx(Assets.vfx(),level);
        e.setPos(x,y,z);
        e.entityData.set(KIND,kind);e.entityData.set(VARIANT,variant);
        e.entityData.set(LIFE,life);e.entityData.set(SCALE,scale);
        level.addFreshEntity(e);
        return e;
    }

    /** 跟随施法者，yOff 为脚底以上的偏移。 */
    public static CbVfx spawnOwned(Level level,Entity owner,int kind,int life,float scale,float yOff){
        CbVfx e=new CbVfx(Assets.vfx(),level);
        if(owner instanceof net.minecraft.server.level.ServerPlayer p)scale*=Malzeno.effectScale(p);
        e.setPos(owner.getX(),owner.getY()+yOff,owner.getZ());
        e.setYRot(owner.getYRot());
        e.setYHeadRot(owner.getYHeadRot());
        e.entityData.set(KIND,kind);
        e.entityData.set(LIFE,life);
        e.entityData.set(SCALE,scale);
        e.entityData.set(OWNER,owner.getId());
        e.entityData.set(YOFF,yOff);
        level.addFreshEntity(e);
        return e;
    }
    public int owner(){return entityData.get(OWNER);}

    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(KIND,0);b.define(VARIANT,0);b.define(LIFE,10);b.define(SCALE,1f);
        b.define(OWNER,-1);b.define(YOFF,1f);b.define(LENGTH,0f);
    }
    public int kind(){return entityData.get(KIND);}
    public int variant(){return entityData.get(VARIANT);}
    public int life(){return entityData.get(LIFE);}
    public float scale(){return entityData.get(SCALE);}
    public float length(){return entityData.get(LENGTH);}

    /** 沿视线拉伸的自家音波炮。 */
    public static CbVfx beam(ServerPlayer p,double length,float width,int life){
        CbVfx e=new CbVfx(Assets.vfx(),p.serverLevel());
        e.setPos(p.getEyePosition());
        e.setYRot(p.getYRot());e.setXRot(p.getXRot());
        e.entityData.set(KIND,SONIC_BEAM);e.entityData.set(LIFE,life);
        e.entityData.set(SCALE,width*Malzeno.effectScale(p));e.entityData.set(LENGTH,(float)length);
        p.serverLevel().addFreshEntity(e);
        return e;
    }

    @Override public void tick(){
        super.tick();
        int owner=owner();
        if(owner>=0 && !((kind()==MISOGI || kind()==TIDE) && tickCount>life()/2)){
            var e=level().getEntity(owner);
            if(e!=null)setPos(e.getX(),e.getY()+entityData.get(YOFF),e.getZ());
            else discard();
        }
        var d=getDeltaMovement();
        if(d.lengthSqr()>1e-7){setPos(getX()+d.x,getY()+d.y,getZ()+d.z);setDeltaMovement(d.scale(0.90));}
        if(tickCount>life()+2)discard();
    }
    @Override public boolean shouldRenderAtSqrDistance(double d){return true;}
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().inflate(26.0);}
    @Override public boolean isPickable(){return false;}
    @Override protected void readAdditionalSaveData(CompoundTag t){
        entityData.set(KIND,t.getInt("vk"));entityData.set(VARIANT,t.getInt("vv"));
        entityData.set(LIFE,t.getInt("vl"));entityData.set(SCALE,t.getFloat("vs"));entityData.set(LENGTH,t.getFloat("vlen"));
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.putInt("vk",kind());t.putInt("vv",variant());t.putInt("vl",life());t.putFloat("vs",scale());t.putFloat("vlen",length());
    }
}
