package demo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;
import java.util.UUID;

public final class WyrmDecoy extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private UUID owner;

    public WyrmDecoy(EntityType<? extends WyrmDecoy> type,Level level){
        super(type,level);
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
    }

    static void spawn(ServerPlayer p){
        var copy=new WyrmDecoy(Assets.DECOY.get(),p.level());
        copy.owner=p.getUUID();
        copy.moveTo(p.getX(),p.getY(),p.getZ(),p.getYRot(),0);
        copy.setYBodyRot(p.getYRot());
        copy.setYHeadRot(p.getYRot());
        if(p.level().addFreshEntity(copy))copy.lure(p);
    }

    private boolean hostile(ServerPlayer p,Mob mob){
        return mob!=this && mob.isAlive() && !p.isAlliedTo(mob) &&
            (mob instanceof Enemy || mob.getTarget()==p || mob.getTarget()==this);
    }

    private void lure(ServerPlayer p){
        for(var mob:level().getEntitiesOfClass(Mob.class,getBoundingBox().inflate(12),
                m->hostile(p,m)&&m.distanceToSqr(this)<=144 && m.canAttack(this) && m.hasLineOfSight(this))){
            if(mob.getTarget()!=this)mob.setTarget(this);
        }
    }

    @Override public void tick(){
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if(!(level() instanceof ServerLevel world))return;
        if(tickCount>=100 || owner==null || !(world.getPlayerByUUID(owner) instanceof ServerPlayer p)
                || !p.isAlive() || !FormIds.owns(p)){discard();return;}
        if(tickCount%5==0)lure(p);
    }

    @Override public boolean hurt(DamageSource source,float amount){
        if(!(level() instanceof ServerLevel world) || isRemoved() || amount<=0 || owner==null
                || !(world.getPlayerByUUID(owner) instanceof ServerPlayer p)
                || source.getEntity()==p || source.getEntity()==null || p.isAlliedTo(source.getEntity()))return false;
        discard();
        world.sendParticles(ParticleTypes.EXPLOSION,getX(),getY()+1,getZ(),1,0,0,0,0);
        world.sendParticles(ParticleTypes.END_ROD,getX(),getY()+1,getZ(),24,.7,.6,.7,.15);
        world.playSound(null,blockPosition(),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,.6f,1.5f);
        for(var mob:world.getEntitiesOfClass(Mob.class,getBoundingBox().inflate(3),
                m->hostile(p,m)&&m.distanceToSqr(this)<=9 && hasLineOfSight(m)))
            mob.hurt(p.damageSources().playerAttack(p),3f);
        return true;
    }

    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeLeashed(){return false;}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){
        controllers.add(new AnimationController<WyrmDecoy>(this,"idle",0,
            state->state.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
    }
}
