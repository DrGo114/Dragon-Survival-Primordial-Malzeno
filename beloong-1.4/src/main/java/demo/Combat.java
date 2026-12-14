package demo;

import java.util.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.core.Holder;

final class Combat {
    /** 生命倍率在 body 的 0.35 里；技能伤害不再额外乘 1.35。 */
    static final float REGULAR_DAMAGE_MULTIPLIER = 1.0f;
    static final float ACTION_VALUE_SCALE = 0.7f;
    static float regularDamage(float amount) {
        return amount * REGULAR_DAMAGE_MULTIPLIER;
    }
    static boolean hostile(ServerPlayer p,LivingEntity target){
        return target!=p&&target.isAlive()&&!p.isAlliedTo(target)&&(!(target instanceof Player other)||p.canHarmPlayer(other));
    }
    static void register(){
        SpeciesRules.register();
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(Combat::changeTarget);bus.addListener(Combat::logout);bus.addListener(Combat::leech);bus.addListener(Combat::contagion);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Passives::preventControl);
        bus.addListener(Passives::shortenAilment);
        ThrowExtras.register();
        bus.addListener(Combat::impact);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Combat::killed);
        bus.addListener(Combat::woundTick);bus.addListener(Combat::basicAttack);bus.addListener(Combat::throwPhysics);
        bus.addListener(Combat::sandEffect);bus.addListener(Combat::startTracking);
    }
    static void changeTarget(LivingChangeTargetEvent event){
        var mob=event.getEntity();
        if(event.getNewAboutToBeSetTarget()!=null && mob.getPersistentData().getLong("mz_disoriented")>mob.level().getGameTime())event.setNewAboutToBeSetTarget(null);
    }
    static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            var state=Malzeno.states.get(p);
            if(state!=null)ArcbladeCycle.finishSuper(p,state);
            SignDelivery.cleanup(p,true);
        }
    }
    static void contagion(LivingDamageEvent.Post event) {
        var source = event.getSource();
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getNewDamage() <= 0 || Finance.derived(source)) return;
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == target
                || source.getDirectEntity() != attacker || source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) return;
        // A direct damage source is not necessarily a melee hit (e.g. thorns or magic).
        if (!(source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.STING))) return;
        if (Passives.infected(attacker)) Passives.infect(target);
    }
    static void leech(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0 || Finance.derived(event.getSource()) || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker==event.getEntity())return;
        boolean dragon=attacker instanceof ServerPlayer p && Malzeno.species(p).equals(FormIds.PRIMORDIAL);
        if(attacker.hasEffect(Assets.BLOOD)||Passives.hasBloodblight(attacker))
            attacker.heal(event.getNewDamage()*(dragon?.5f:.25f));
    }
    static final class Wave {
        Vec3 pos; final Vec3 direction; final float damage; final boolean mark;
        int remaining=11;
        final Set<UUID> hit=new HashSet<>();
        Wave(ServerPlayer p,float damage,boolean mark){
            this.pos=p.getEyePosition().add(p.getLookAngle().scale(.6));this.direction=p.getLookAngle();this.damage=damage;this.mark=mark;
            Assets.particle(p,"moon_sword",pos,direction.scale(2.7));
        }
        boolean advance(ServerPlayer p){
            Vec3 next=pos.add(direction.scale(2.7));
            var wall=p.level().clip(new ClipContext(pos,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            var end=wall.getLocation();
            for(var entity:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(pos,end).inflate(2,.5,2),t->hostile(p,t))){
                if(!hit.contains(entity.getUUID())&&entity.getBoundingBox().inflate(1.7,.45,1.7).clip(pos,end).isPresent()&&p.hasLineOfSight(entity)){
                    hit.add(entity.getUUID());deal(p,entity,damage);
                    if(mark)entity.getPersistentData().putInt("mz_mark",5);
                    else entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,300,1));
                }
            }
            pos=end;return --remaining==0||wall.getType()!=HitResult.Type.MISS;
        }
    }
    static void syncMark(ServerLevel level,LivingEntity target,Holder<MobEffect> mark){
        var effect=target.getEffect(mark);
        var chunk=level.getChunkSource();
        if(effect!=null)chunk.broadcastAndSend(target,new ClientboundUpdateMobEffectPacket(target.getId(),effect,false));
        else chunk.broadcastAndSend(target,new ClientboundRemoveMobEffectPacket(target.getId(),mark));
    }
    static void syncMarks(LivingEntity target){
        if(!(target.level() instanceof ServerLevel level))return;
        syncMark(level,target,Assets.SUN_MARK);
        syncMark(level,target,Assets.MOON_MARK);
    }
    static void startTracking(PlayerEvent.StartTracking e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof LivingEntity le))return;
        if(!(le.level() instanceof ServerLevel level))return;
        for(Holder<MobEffect> mark:new Holder[]{Assets.SUN_MARK,Assets.MOON_MARK}){
            var effect=le.getEffect(mark);
            if(effect!=null)p.connection.send(new ClientboundUpdateMobEffectPacket(le.getId(),effect,false));
        }
    }
    static boolean deal(ServerPlayer p,LivingEntity target,float amount){
        return deal(p,target,amount,Malzeno.state(p).action);
    }
    static boolean deal(ServerPlayer p,LivingEntity target,float amount,String act){
        return deal(p,target,amount,act,Malzeno.state(p).castStart);
    }
    static boolean deal(ServerPlayer p,LivingEntity target,float amount,String act,long castId){
        return deal(p,target,amount,act,castId,1f);
    }
    static boolean deal(ServerPlayer p,LivingEntity target,float amount,String act,long castId,float arcMultiplier){
        return dealResolved(p,target,amount*Malzeno.damageScale(p),act,castId,arcMultiplier);
    }
    static boolean dealResolved(ServerPlayer p,LivingEntity target,float amount,String act,long castId,float arcMultiplier){
        return settleSkillDamage(p,target,regularDamage(amount),act,castId,arcMultiplier);
    }
    static boolean settleSkillDamage(ServerPlayer p,LivingEntity target,float amount,String act,long castId,float arcMultiplier){
        amount *= ACTION_VALUE_SCALE;
        var st=Malzeno.state(p);
        boolean hadBlood=Passives.infected(target);
        boolean moon=act.equals("moonlight_sonata"),sun=act.equals("sunset_slash");
        boolean oldSun=target.hasEffect(Assets.SUN_MARK),oldMoon=target.hasEffect(Assets.MOON_MARK);
        boolean cross=(moon&&oldSun)||(sun&&oldMoon);
        float dmg=cross?amount*1.5f:amount;
        var type=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypesCB.SKILL);
        boolean hit=target.hurt(ArcbladeDamageSource.create(type,p,p,arcMultiplier),dmg);
        if(!hit)return false;
        if(st.form.equals("blood_erosion")&&!act.equals("flash_strike")){
            if(hadBlood&&!st.bloodCdProc&&(act.equals("heart_stab")||act.equals("hagun_slash")||act.equals("ruin_burst")||act.equals("ripper_lance"))){
                st.bloodCdProc=true;Malzeno.cutOtherCooldowns(p,act,10);
            }
            Passives.infect(target);
        }
        // 命中确认后才替换印记（致命一击按结算时已有的印记发放奖励）
        if(moon||sun){
            target.getPersistentData().putLong("mz_mark_killer",p.getUUID().getMostSignificantBits());
            if(moon){if(oldSun)target.removeEffect(Assets.SUN_MARK);target.addEffect(new net.minecraft.world.effect.MobEffectInstance(Assets.MOON_MARK,600,0,false,false,true));}
            else{if(oldMoon)target.removeEffect(Assets.MOON_MARK);target.addEffect(new net.minecraft.world.effect.MobEffectInstance(Assets.SUN_MARK,600,0,false,false,true));}
            syncMarks(target);
            // 基础激励：每次释放首次有效命中 +1（强化时）
            if(st.empowered&&st.castClaims.add("base:"+castId)){
                Malzeno.chargeVein(p,"rawbase:"+castId);
                if(st.charged){Malzeno.chargeVein(p,"rawbase2:"+castId);if(Diag.enabled()) Diag.log("[MZVEIN] charged base +2 cast="+castId);}
            }
            // 交叉奖励：每次释放只结算一次，伤害已翻倍
            if(st.empowered&&cross&&st.castClaims.add("cross:"+castId)){
                Malzeno.chargeVein(p,"rawcross:"+castId);
                Malzeno.cutCooldown(p,moon?"sunset_slash":"moonlight_sonata",20);
            }
        } else if(!act.equals("throw")) {
            Malzeno.chargeVein(p);
        }
        return true;
    }
    static void basicAttack(AttackEntityEvent e){
        if (SpeciesRules.restricted(e.getEntity(), e.getEntity().getMainHandItem())) { e.setCanceled(true); return; }
        if(e.getEntity() instanceof ServerPlayer p&&HiddenUltimate.locked(p)){e.setCanceled(true);return;}
        if(e.getEntity() instanceof ServerPlayer p&&Malzeno.species(p).equals(FormIds.PRIMORDIAL)&&Malzeno.state(p).action.isEmpty()){
            Malzeno.anim(p,p.isInWater()?"bite":!p.onGround()?"NormalAttack_air":p.isShiftKeyDown()?"NormalAttack_sneak":"NormalAttack_stand");
        }
    }
    /** 沙子致盲期间拒绝任何移除（牛奶、净化、其他 mod）。 */
    static void sandEffect(MobEffectEvent.Remove e){
        if(e.getEntity().level().isClientSide())return;
        if(!e.getEffect().value().equals(MobEffects.DARKNESS.value()))return;
        long until=e.getEntity().getPersistentData().getLong("mz_sand_until");
        if(until>e.getEntity().level().getGameTime())e.setCanceled(true);
    }
    static void killed(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer recipient){Malzeno.vein(recipient,0);
            ArcbladeCycle.reset(recipient);
            SignDelivery.cleanup(recipient,true);
            Malzeno.states.remove(recipient);
            recipient.getPersistentData().remove("mz_transform_end");
        }
        if(e.getSource().getEntity() instanceof ServerPlayer p&&Passives.isMalzeno(p)){
            if(Passives.hasHunterInstinct(p))Malzeno.cutAllCooldowns(p,20);
            // 两种形态都按击杀时仍在生效的印记结算。
            boolean pm=e.getEntity().hasEffect(Assets.MOON_MARK);
            boolean ps=e.getEntity().hasEffect(Assets.SUN_MARK);
            if(pm)Malzeno.bal(p,Malzeno.bal(p)+20);
            else if(ps)Malzeno.bal(p,Malzeno.bal(p)-20);
            // 变身/超杀期间击杀：无敌帧延长到 5 秒
            if(Malzeno.state(p).invulnUntil>0)Malzeno.skillKill(p);
        }
    }
    static void throwPhysics(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof net.minecraft.world.entity.projectile.Snowball ball))return;
        if(ball.level().isClientSide()||!ball.getTags().contains("mz_throw")||ball.onGround())return;
        var bl=Malzeno.ballistics();
        double base=Malzeno.num(bl,"gravity",0.03);
        double scale=ball.getTags().contains("mz_heavy")?Malzeno.num(bl,"heavy_gravity_scale",2.0)
            :ball.getTags().contains("mz_charged")?Malzeno.num(bl,"charged_gravity_scale",0.5):1.0;
        double delta=base-(base*scale);
        if(delta!=0)ball.setDeltaMovement(ball.getDeltaMovement().add(0,delta,0));
    }
    static void woundTick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof LivingEntity target)||target.level().isClientSide())return;
        Carry.collide(target);var data=target.getPersistentData();long now=target.level().getGameTime();
        Passives.tickBloodblight(target);
        if(target.hasEffect(Assets.LACERATION)){
            // 蹲下不动 2 秒可以止住流血
            if(target.isShiftKeyDown()&&target.getDeltaMovement().horizontalDistanceSqr()<.0001){
                int still=data.getInt("mz_still")+1;data.putInt("mz_still",still);
                if(still>=40){target.removeEffect(Assets.LACERATION);data.remove("mz_still");}
            }else data.remove("mz_still");
            if(target.tickCount%20==0)target.hurt(target.damageSources().magic(),2);
        }
    }
    static void impact(ProjectileImpactEvent event){
        if(!event.getProjectile().isAlive()||!(event.getProjectile() instanceof net.minecraft.world.entity.projectile.Snowball ball)||!ball.getTags().contains("mz_throw")||!(ball.getOwner() instanceof ServerPlayer p))return;
        boolean hit=event.getRayTraceResult() instanceof EntityHitResult;
        var item=ball.getItem();String id=BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        boolean blocked=false;
        boolean landed=false, emptied=false;
        boolean special=FormIds.PRIMORDIAL.equals(FormIds.species(p));
        boolean bucket=special && ThrowExtras.bucket(item);
        boolean financialHit=false;
        if(hit&&((EntityHitResult)event.getRayTraceResult()).getEntity() instanceof LivingEntity target&&hostile(p,target)){
            boolean guarded=target instanceof Player defender&&defender.isBlocking()&&defender.getLookAngle().dot(ball.getDeltaMovement())<0;
            if(guarded&&!ball.getTags().contains("mz_charged")){blocked=true;((Player)target).disableShield();}else{
                var flight=ball.getPersistentData();
                float amount=flight.contains(DragonDamage.THROW_SNAPSHOT)?flight.getFloat(DragonDamage.THROW_SNAPSHOT)
                    :DragonDamage.thrownItemDamage(p,item,id.contains("anvil"));
                var type=ball.getTags().contains("mz_charged")?DamageTypesCB.CHARGED:DamageTypesCB.SKILL;
                var source=new net.minecraft.world.damagesource.DamageSource(p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(type),ball,p);
                var damage=FinanceThrow.hurt(ball,target,source,regularDamage(amount)*ArcbladeCycle.thrownMultiplier(ball)*ACTION_VALUE_SCALE);
                landed=damage.landed();
                if(landed){
                    Malzeno.chargeVein(p);
                    if(bucket)emptied=ThrowExtras.pour(p,target,item);
                    else if(special)ThrowExtras.hit(p,target,item);
                }
                if(id.contains("glass")||item.getItem() instanceof PotionItem)target.addEffect(new MobEffectInstance(Assets.LACERATION,100));
                if(item.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS) instanceof net.minecraft.world.item.alchemy.PotionContents potions)
                    for(var effect:potions.getAllEffects())target.addEffect(new MobEffectInstance(effect));
                if(id.contains("brick")){target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60));target.addEffect(new MobEffectInstance(MobEffects.CONFUSION,60));}
                boolean rusty=!id.startsWith("waxed_")&&(id.contains("exposed")||id.contains("weathered")||id.contains("oxidized"));
                if(rusty){
                    float chance=id.contains("oxidized")?1f:id.contains("weathered")?.75f:.5f;
                    if(p.getRandom().nextFloat()<chance){target.addEffect(new MobEffectInstance(Assets.TETANUS,100));target.addEffect(new MobEffectInstance(MobEffects.POISON,100));}
                }
                // 沙子类：强制 5 秒黑暗（监守者同款），期间不可驱散
                if(id.contains("sand")||id.contains("gravel")){
                    target.getPersistentData().putLong("mz_sand_until",target.level().getGameTime()+100);
                    target.addEffect(new MobEffectInstance(MobEffects.DARKNESS,100,0,false,true,true));
                }
                if(id.contains("magma")||id.contains("lava"))target.igniteForSeconds(5);
                if(id.contains("ice")||id.contains("snow"))target.setTicksFrozen(target.getTicksRequiredToFreeze()+60);
                if(damage.effective()&&FinanceThrow.claimEffect(ball,p))financialHit=Finance.applyThrow(p,target,item);
            }
        }
        if(bucket && !ball.getTags().contains("mz_free_throw"))
            ball.spawnAtLocation(emptied?net.minecraft.world.item.Items.BUCKET.getDefaultInstance():item.copyWithCount(1));
        if(!blocked&&id.contains("sign")&&event.getRayTraceResult() instanceof EntityHitResult impact&&impact.getEntity() instanceof ServerPlayer recipient&&recipient.isAlive()&&hostile(p,recipient))SignDelivery.open(recipient,item.copyWithCount(1));
        else if(item.getItem() instanceof BoatItem||item.getItem() instanceof MinecartItem){
            boolean boarded=false;
            if(!blocked&&(!item.is(net.minecraft.world.item.Items.TNT_MINECART)||landed)&&event.getRayTraceResult() instanceof EntityHitResult impact&&impact.getEntity() instanceof LivingEntity rider&&hostile(p,rider)&&!rider.isPassenger()){
                Entity vehicle;
                if(item.getItem() instanceof BoatItem){
                    var boat=id.contains("chest")?new net.minecraft.world.entity.vehicle.ChestBoat(p.level(),rider.getX(),rider.getY(),rider.getZ()):new net.minecraft.world.entity.vehicle.Boat(p.level(),rider.getX(),rider.getY(),rider.getZ());
                    String wood=id.replaceAll("(_chest)?_(boat|raft)$","");boat.setVariant(net.minecraft.world.entity.vehicle.Boat.Type.byName(wood));vehicle=boat;
                }else{var type=switch(id){case "tnt_minecart"->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.TNT;case "furnace_minecart"->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.FURNACE;case "command_block_minecart"->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.COMMAND_BLOCK;case "chest_minecart"->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.CHEST;case "hopper_minecart"->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.HOPPER;default->net.minecraft.world.entity.vehicle.AbstractMinecart.Type.RIDEABLE;};vehicle=net.minecraft.world.entity.vehicle.AbstractMinecart.createMinecart(p.serverLevel(),rider.getX(),rider.getY(),rider.getZ(),type,item,p);}
                if(p.level().addFreshEntity(vehicle)){
                    boarded=rider.startRiding(vehicle,true);
                    if(!boarded)vehicle.discard();
                    else if(special && landed && vehicle instanceof net.minecraft.world.entity.vehicle.MinecartTNT cart) ThrowExtras.arm(p,cart);
                }
            }
            if(!boarded&&!ball.getTags().contains("mz_free_throw"))ball.spawnAtLocation(item.copyWithCount(1));
        }else if(!financialHit&&(item.getItem() instanceof TieredItem||item.getItem() instanceof TridentItem
            || DragonDamage.weaponDamage(item)>0 || id.contains("sign")))ball.spawnAtLocation(item.copyWithCount(1));
        if(id.equals("tnt")){
            p.level().explode(ball,ball.getX(),ball.getY(),ball.getZ(),3,
                net.minecraft.world.level.Level.ExplosionInteraction.NONE);
        }
        var s=Malzeno.state(p);
        if(hit&&ball.getTags().contains("amala")||!hit&&ball.getTags().contains("blood_erosion")){
            if(FinanceThrow.isQualifiedThrow(ball))FinanceThrow.rebate(ball,p,40);
            else s.available.computeIfPresent("throw",(k,t)->Math.max(p.level().getGameTime(),t-40));
        }
        event.setCanceled(true);ball.discard();
    }
}

