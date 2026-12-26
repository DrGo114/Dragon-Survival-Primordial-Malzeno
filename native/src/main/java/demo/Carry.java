package demo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import java.util.*;

final class Carry {
    static LivingEntity select(ServerPlayer p){
        Vec3 from=p.getEyePosition(),end=from.add(p.getLookAngle().scale(Malzeno.grabRange(p)));
        Vec3 clipped=p.level().clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        LivingEntity chosen=null;double nearest=Double.MAX_VALUE;
        for(var t:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,clipped).inflate(.5),t->Combat.hostile(p,t)&&!t.isInvulnerable()&&!t.isSpectator()&&!t.getType().toString().contains("touhou_little_maid")&&(!(t instanceof ServerPlayer other)||!other.isCreative()))){
            if(Malzeno.states.values().stream().anyMatch(s->s.carried==t))continue;
            var box=t.getBoundingBox().inflate(.25);var contact=box.clip(from,clipped);
            if(contact.isEmpty()&&!box.contains(from))continue;
            double distance=contact.map(from::distanceToSqr).orElse(0d);
            if(distance<nearest){chosen=t;nearest=distance;}
        }
        return chosen;
    }
    static void cancel(ServerPlayer who){
        for(var entry:Malzeno.states.entrySet()){
            var s=entry.getValue();if(!s.hold.equals("throw")||(entry.getKey()!=who&&s.carried!=who))continue;
            if(s.carried!=null){s.carried.fallDistance=0;s.carried.setDeltaMovement(Vec3.ZERO);}
            resumeAi(s.carried);s.carried=null;s.hold="";s.throwCancelled=true;
            by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData.getData(entry.getKey()).stopCasting(entry.getKey());return;
        }
    }
    static void launched(ServerPlayer p,LivingEntity held,float arcMultiplier){
        ArcbladeCycle.captureThrow(held,arcMultiplier);
        var data=held.getPersistentData();data.putUUID("mz_throw_owner",p.getUUID());data.putLong("mz_throw_start",p.level().getGameTime());
        var cg=Malzeno.creatureThrow();double speed=held instanceof IronGolem?cg[1]:cg[0];Malzeno.push(held,p.getLookAngle().scale(speed).add(0,cg[2],0));
        align(held);
    }
    static void pauseAi(Entity e){
        if(!(e instanceof LivingEntity le))return;var d=le.getPersistentData();
        if(le instanceof Mob m&&!d.contains("mz_prev_noai")){d.putBoolean("mz_prev_noai",m.isNoAi());m.setNoAi(true);m.setTarget(null);m.getNavigation().stop();}
        d.putBoolean("mz_carried",true);
    }
    static void resumeAi(Entity e){
        if(!(e instanceof LivingEntity le))return;var d=le.getPersistentData();
        if(le instanceof Mob m&&d.contains("mz_prev_noai")){m.setNoAi(d.getBoolean("mz_prev_noai"));d.remove("mz_prev_noai");}
        d.remove("mz_carried");
    }
    static void align(LivingEntity e){
        var v=e.getDeltaMovement();double h=Math.sqrt(v.x*v.x+v.z*v.z);
        if(h<1e-4&&Math.abs(v.y)<1e-4)return;
        float yaw=(float)(Math.toDegrees(Math.atan2(v.z,v.x))-90.0);
        float pitch=(float)(-Math.toDegrees(Math.atan2(v.y,h)));
        e.setYRot(yaw);e.setYHeadRot(yaw);e.setYBodyRot(yaw);e.setXRot(pitch);
    }
    static float creatureBaseDamage(LivingEntity e){
        float golem=16f,normal=8f;
        try{
            var cfg=Malzeno.skills.get("throw");
            if(cfg!=null&&cfg.has("creature")){
                var c=cfg.getAsJsonObject("creature");
                if(c.has("iron_golem"))golem=c.get("iron_golem").getAsFloat();
                if(c.has("normal"))normal=c.get("normal").getAsFloat();
            }
        }catch(Throwable ignored){}
        return e instanceof IronGolem?golem:normal;
    }
    static boolean dealCreatureThrowHit(ServerPlayer owner,LivingEntity thrown,LivingEntity victim,long castId,float arcMultiplier){
        return Combat.deal(owner,victim,creatureBaseDamage(thrown)*arcMultiplier,"throw",castId,arcMultiplier);
    }
    static void collide(LivingEntity thrown){
        var data=thrown.getPersistentData();if(!data.hasUUID("mz_throw_owner")||!(thrown.level() instanceof net.minecraft.server.level.ServerLevel level))return;
        align(thrown);
        // 铁傀儡按铁砧那套更沉的弹道走
        if(thrown instanceof IronGolem){
            var v=thrown.getDeltaMovement();
            thrown.setDeltaMovement(v.x*.99,v.y-.06,v.z*.99);
        }
        int elapsed=(int)(level.getGameTime()-data.getLong("mz_throw_start"));
        if(!(level.getPlayerByUUID(data.getUUID("mz_throw_owner")) instanceof ServerPlayer p)||elapsed>60||!thrown.isAlive()){data.remove("mz_throw_owner");data.remove("mz_direct_flow");ArcbladeCycle.captureThrow(thrown,1f);return;}
        if(elapsed<2)return;
        var targets=level.getEntitiesOfClass(LivingEntity.class,thrown.getBoundingBox().inflate(.35),t->t!=thrown&&Combat.hostile(p,t));
        if(targets.isEmpty()&&!thrown.onGround()&&!thrown.horizontalCollision)return;
        data.remove("mz_throw_owner");
        float arcMultiplier=ArcbladeCycle.thrownMultiplier(thrown);
        float amount=creatureBaseDamage(thrown)*arcMultiplier*Math.max(1f,data.getFloat("mz_direct_flow"));
        data.remove("mz_direct_flow");
        ArcbladeCycle.captureThrow(thrown,1f);
        for(var target:targets){
            if(target instanceof net.minecraft.world.entity.player.Player pl&&pl.isBlocking()&&pl.getLookAngle().dot(thrown.position().subtract(pl.position()))>0){pl.disableShield();continue;}
            Combat.deal(p,target,amount,"throw",data.getLong("mz_throw_cast"),arcMultiplier);
            if(thrown instanceof Blaze||thrown instanceof MagmaCube)target.igniteForSeconds(4);
        }
        Combat.deal(p,thrown,amount,"throw",data.getLong("mz_throw_cast"),arcMultiplier);
        if(!thrown.isAlive()&&level.random.nextFloat()<.25f){
            if(thrown instanceof net.minecraft.world.entity.npc.Villager villager){
                var offers=villager.getOffers();
                if(!offers.isEmpty())villager.spawnAtLocation(offers.get(level.random.nextInt(offers.size())).getResult().copy());
            }else if(thrown instanceof AbstractIllager)thrown.spawnAtLocation(net.minecraft.world.item.Items.EMERALD);
            else if(thrown instanceof Witch){
                var potion=java.util.List.of(net.minecraft.world.item.alchemy.Potions.HEALING,net.minecraft.world.item.alchemy.Potions.SWIFTNESS,net.minecraft.world.item.alchemy.Potions.FIRE_RESISTANCE);
                thrown.spawnAtLocation(net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION,potion.get(level.random.nextInt(potion.size()))));
            }
        }
        if(thrown instanceof net.minecraft.world.entity.monster.warden.Warden warden){
            data.putLong("mz_disoriented",level.getGameTime()+100);
            if(warden.getTarget()!=null)warden.clearAnger(warden.getTarget());
            warden.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
        }
        if(thrown instanceof Creeper creep && creep.isAlive()){
            var state=creep.saveWithoutId(new net.minecraft.nbt.CompoundTag());state.putShort("Fuse",(short)1);creep.load(state);creep.ignite();
        }
        if(thrown instanceof IronGolem iron)iron.setTarget(p);
    }
}
