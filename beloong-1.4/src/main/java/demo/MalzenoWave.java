package demo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/**
 * 剑气实体：朝施法者视线方向直线飞行，沿途命中。
 * 渲染成两张交叉面片（X 形），贴图按寿命取帧。
 * 参数来自 skills.json 的 wave 段。
 */
public class MalzenoWave extends Projectile {
    private static final EntityDataAccessor<Float> RADIUS =
        SynchedEntityData.defineId(MalzenoWave.class, EntityDataSerializers.FLOAT);
    /** 出膛朝向（度）。单独同步，避免客户端用 yRot/yRotO 插值导致朝向乱跳。 */
    private static final EntityDataAccessor<Float> DIR_YAW =
        SynchedEntityData.defineId(MalzenoWave.class, EntityDataSerializers.FLOAT);
    /** 0=龙形态无垢斩击 1=龙娘月光剑气（贴图不同）。 */
    private static final EntityDataAccessor<Integer> KIND =
        SynchedEntityData.defineId(MalzenoWave.class, EntityDataSerializers.INT);

    private final Set<UUID> victims=new HashSet<>();
    boolean itemMoon;
    @Override public boolean shouldBeSaved() { return !itemMoon && super.shouldBeSaved(); }
    private int life;
    private int maxLife=12;
    private float damage=8f;
    private boolean damageResolved;
    private String action="";
    private long castId=0L;
    public void action(String a){action=a;}
    public void castId(long id){castId=id;}
    private String veinKey="";
    public void veinKey(String k){veinKey=k;}
    private float speed=1.1f;

    public MalzenoWave(EntityType<? extends MalzenoWave> type,Level level){super(type,level);}
    public MalzenoWave(Level level,LivingEntity owner){super(Assets.wave(),level);setOwner(owner);}

    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(RADIUS,2.0f);
        b.define(DIR_YAW,0.0f);
        b.define(KIND,0);
    }
    public int kind(){return entityData.get(KIND);}
    public void kind(int k){entityData.set(KIND,k);}
    public float dirYaw(){return entityData.get(DIR_YAW);}
    public void dirYaw(float yaw){entityData.set(DIR_YAW,yaw);setYRot(yaw);yRotO=yaw;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        life=tag.getInt("mz_life");maxLife=tag.getInt("mz_max");damage=tag.getFloat("mz_dmg");speed=tag.getFloat("mz_spd");
        damageResolved=tag.getBoolean("mz_dmg_resolved");
        action=tag.getString("mz_action");castId=tag.getLong("mz_cast");
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        tag.putInt("mz_life",life);tag.putInt("mz_max",maxLife);tag.putFloat("mz_dmg",damage);tag.putFloat("mz_spd",speed);
        tag.putBoolean("mz_dmg_resolved",damageResolved);
        tag.putString("mz_action",action);tag.putLong("mz_cast",castId);
    }

    public float radius(){return entityData.get(RADIUS);}
    public void radius(float r){entityData.set(RADIUS,r);}
    public int life(){return life;}
    public int maxLife(){return maxLife;}
    public void setup(int maxLife,float damage,float speed,float radius){
        this.maxLife=maxLife;this.damage=damage;this.speed=speed;this.damageResolved=true;radius(radius);
    }

    @Override public void tick(){
        super.tick();
        if(level().isClientSide()){life++;return;}
        if(life++>maxLife){discard();return;}
        // 沿视线方向前进
        Vec3 dir=getDeltaMovement();
        if(dir.lengthSqr()<1e-6)dir=Vec3.directionFromRotation(getXRot(),getYRot());
        Vec3 next = position().add(dir.scale(speed));
        if (itemMoon && level().clip(new net.minecraft.world.level.ClipContext(position(), next,
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
            .getType() != net.minecraft.world.phys.HitResult.Type.MISS) { discard(); return; }
        setPos(next);
        // 命中判定：一次一个目标只打一次
        float r=radius();
        AABB box=new AABB(position().add(-r,-r,-r),position().add(r,r,r));
        for(LivingEntity t:level().getEntitiesOfClass(LivingEntity.class,box,x->x!=getOwner()&&x.isAlive()&&!x.isSpectator())){
            if (itemMoon && t.getBoundingBox().getCenter().subtract(position()).dot(dir) < -speed) continue;
            if(!victims.add(t.getUUID()))continue;
            if (itemMoon) { MaidenArms.moonHit(this, t, damage); continue; }
            Entity owner=getOwner();
            if(owner instanceof net.minecraft.server.level.ServerPlayer sp){
                float resolved=damageResolved?damage:damage*Malzeno.damageScale(sp);
                Combat.dealResolved(sp,t,resolved,action,castId,ArcbladeCycle.thrownMultiplier(this));
            }
            else if(owner instanceof LivingEntity le){
                t.hurt(level().damageSources().mobProjectile(this,le),damage);
            }
            else t.hurt(level().damageSources().magic(),damage);
        }
    }

    @Override protected double getDefaultGravity(){return 0.0;}
}
