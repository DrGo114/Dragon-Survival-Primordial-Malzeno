package demo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class ThrowExtras {
    private static final String EXPIRES = "malzeno_throw_expiry";
    private static final String OWNER = "malzeno_throw_owner";
    private static final String SWARM = "mz_summoned_bee";
    private static final String FUSE = "mz_cart_fuse";

    static void register() {
        NeoForge.EVENT_BUS.addListener(ThrowExtras::tick);
        NeoForge.EVENT_BUS.addListener(ThrowExtras::drops);
        NeoForge.EVENT_BUS.addListener(ThrowExtras::xp);
        NeoForge.EVENT_BUS.addListener(ThrowExtras::explosion);
    }

    static boolean allows(ServerPlayer p, BlockPos pos, ItemStack item) {
        var level = p.serverLevel();
        return p.mayBuild() && level.isInWorldBounds(pos) && level.hasChunkAt(pos)
            && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(p,pos)
            && p.mayUseItemAt(pos,Direction.UP,item);
    }

    static boolean bucket(ItemStack item) {
        return item.is(Items.POWDER_SNOW_BUCKET) || item.is(Items.WATER_BUCKET)
            || item.is(Items.LAVA_BUCKET) || item.is(Items.PUFFERFISH_BUCKET)
            || item.is(Items.SALMON_BUCKET) || item.is(Items.COD_BUCKET)
            || item.is(Items.TROPICAL_FISH_BUCKET) || item.is(Items.AXOLOTL_BUCKET)
            || item.is(Items.TADPOLE_BUCKET);
    }

    static boolean pour(ServerPlayer p, LivingEntity target, ItemStack stack) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = target.blockPosition();
        if (!allows(p,pos,stack) || !level.isEmptyBlock(pos)) return false;
        var container = (DispensibleContainerItem)stack.getItem();
        boolean evaporates = level.dimensionType().ultraWarm() && !stack.is(Items.LAVA_BUCKET)
            && !stack.is(Items.POWDER_SNOW_BUCKET);
        if (evaporates && container instanceof MobBucketItem) return false;
        var snapshot = BlockSnapshot.create(level.dimension(),level,pos);
        if (!container.emptyContents(p,level,pos,null)) return false;
        var placed = level.getBlockState(pos);
        if (!evaporates && EventHooks.onBlockPlace(p,snapshot,Direction.UP)) {
            if(level.getBlockState(pos)==placed) snapshot.restore();
            return false;
        }
        container.checkExtraContent(p,level,stack,pos);
        if (stack.is(Items.PUFFERFISH_BUCKET))
            target.addEffect(new MobEffectInstance(MobEffects.POISON,100,1),p);
        return true;
    }

    static void hit(ServerPlayer p, LivingEntity target, ItemStack stack) {
        if (stack.is(Items.BEE_NEST)) {
            BlockPos floor = target.blockPosition().below();
            for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++)
                HoneyFloor.place(p, floor.offset(x,0,z),stack);
        } else if (stack.is(Items.BEEHIVE)) {
            swarm(p,target);
        } else if (stack.is(Items.BELL) && target instanceof ServerPlayer victim) {
            victim.addEffect(new MobEffectInstance(Assets.DIZZY,40,0),p);
            victim.level().playSound(null,victim.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.PLAYERS,1f,1f);
        }
    }

    private static LivingEntity nearest(ServerPlayer p,Bee bee) {
        return bee.level().getEntitiesOfClass(LivingEntity.class,bee.getBoundingBox().inflate(16),
            e -> !e.getTags().contains(SWARM) && (e==p || Combat.hostile(p,e)) && bee.canAttack(e)
                && bee.distanceToSqr(e)<=256 && bee.hasLineOfSight(e))
            .stream().min(Comparator.comparingDouble(bee::distanceToSqr)).orElse(null);
    }

    private static void aim(ServerPlayer p,Bee bee) {
        LivingEntity next = nearest(p,bee);
        bee.setTarget(next);
        bee.setPersistentAngerTarget(next==null?null:next.getUUID());
        bee.setRemainingPersistentAngerTime(next==null?0:300);
    }

    private static void swarm(ServerPlayer p,LivingEntity target) {
        ServerLevel level=p.serverLevel();
        for(int i=0;i<5;i++) {
            Bee bee=new Bee(EntityType.BEE,level);
            double a=i*2*Math.PI/5;
            bee.setPos(target.getX()+Math.cos(a),target.getY()+.6,target.getZ()+Math.sin(a));
            if(!level.noCollision(bee)) bee.setPos(target.getX(),target.getY()+.1,target.getZ());
            if(!level.getBlockCollisions(bee,bee.getBoundingBox()).iterator().hasNext()) {
                bee.addTag(SWARM);
                bee.getPersistentData().putLong(EXPIRES,level.getGameTime()+300);
                bee.getPersistentData().putUUID(OWNER,p.getUUID());
                bee.setStayOutOfHiveCountdown(600);
                if(level.addFreshEntity(bee)) aim(p,bee);
            }
        }
    }

    static void arm(ServerPlayer p,MinecartTNT cart) {
        cart.addTag(FUSE);
        cart.getPersistentData().putUUID(OWNER,p.getUUID());
        cart.getPersistentData().putLong(EXPIRES,cart.level().getGameTime()+20);
        cart.level().playSound(null,cart.blockPosition(),SoundEvents.TNT_PRIMED,SoundSource.BLOCKS,1f,1f);
    }

    private static void tick(EntityTickEvent.Post event) {
        Entity e=event.getEntity();
        if (!(e instanceof Bee || e instanceof MinecartTNT) || !(e.level() instanceof ServerLevel level)
            || e.isRemoved()) return;
        if (e instanceof Bee bee && e.getTags().contains(SWARM)) {
            var data=e.getPersistentData();
            if(level.getGameTime()>=data.getLong(EXPIRES) || !data.hasUUID(OWNER)) {bee.discard();return;}
            if(bee.tickCount%10==0 && !bee.hasStung()) {
                if(!(level.getPlayerByUUID(data.getUUID(OWNER)) instanceof ServerPlayer p)) bee.discard();
                else if (bee.getTarget()==null || !bee.getTarget().isAlive() || bee.getTarget().getTags().contains(SWARM)
                        || (bee.getTarget()!=p && !Combat.hostile(p,bee.getTarget()))) aim(p,bee);
            }
        } else if(e instanceof MinecartTNT cart && e.getTags().contains(FUSE)) {
            long left=cart.getPersistentData().getLong(EXPIRES)-level.getGameTime();
            if(left>0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                cart.getX(),cart.getY()+.7,cart.getZ(),2,.1,.1,.1,.01);
            else {
                cart.ejectPassengers();
                level.explode(cart,cart.getX(),cart.getY(),cart.getZ(),4f,Level.ExplosionInteraction.NONE);
                cart.discard();
            }
        }
    }

    private static void explosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if(!(event.getExplosion().getDirectSourceEntity() instanceof MinecartTNT cart)
            || !cart.getTags().contains(FUSE)) return;
        event.getAffectedBlocks().clear();
        var data=cart.getPersistentData();
        var owner=data.hasUUID(OWNER)?cart.level().getPlayerByUUID(data.getUUID(OWNER)):null;
        event.getAffectedEntities().removeIf(e -> e==cart || (e!=owner && (owner==null
            ? e instanceof ServerPlayer : owner.isAlliedTo(e) || (e instanceof ServerPlayer victim && !owner.canHarmPlayer(victim)))));
    }

    private static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if(event.getEntity() instanceof Bee bee && bee.getTags().contains(SWARM)) event.setCanceled(true);
    }
    private static void xp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if(event.getEntity() instanceof Bee bee && bee.getTags().contains(SWARM)) event.setDroppedExperience(0);
    }
}

