package demo;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.Tags;

/** One server-owned, non-persistent cast. All target and resource checks stay here. */
final class DragonSuper {
    private final ServerLevel level;
    private final long start;
    private final boolean tide,pure,fast;
    private final int duration;
    private final float damage,rock,maxHealth;
    private final CbVfx fx;
    private final Set<UUID> hits=new HashSet<>();
    private final List<Knock> pushes=new ArrayList<>();
    private UUID locked;
    private boolean fired,warped,landed;
    private Vec3 anchor;

    DragonSuper(ServerPlayer p,boolean tide){
        this.tide=tide;
        level=p.serverLevel();
        start=level.getGameTime();
        anchor=p.position();
        String form=Malzeno.form(p);
        pure=form.equals("amala");
        int spent=SuperMotion.veins(tide,form,Malzeno.vein(p));
        float flow=Malzeno.state(p).flow.consume(p);
        fast=flow>1;
        duration=Zanshin.duration(30,flow);
        maxHealth=p.getMaxHealth();
        int stacks=ArcbladeCycle.currentStacks(p);
        damage=Malzeno.extinctionDamage(p,flow,stacks)*SuperMotion.ratio(spent);
        rock=Malzeno.damageScale(p)*.8f*ArcbladeCycle.damageMultiplier(stacks)*flow;
        ArcbladeCycle.reset(p);
        if(spent>0)Malzeno.vein(p,Malzeno.vein(p)-spent);
        Malzeno.balForce(p,SuperMotion.spend(Malzeno.bal(p)));
        Malzeno.beginSkillHover(p);
        Malzeno.push(p,Vec3.ZERO);
        Malzeno.anim(p,(tide?"SP_Skill_ScarletTide":"SP_Skill_Misogi")+(fast?"_flow":""));
        Malzeno.sound(p,tide?"minecraft:entity.warden.sonic_charge":"misogi");
        fx=CbVfx.spawnOwned(level,p,tide?CbVfx.TIDE:CbVfx.MISOGI,
                Zanshin.duration(tide?44:50,flow),1,0);
        if(!tide)CbVfx.spawn(level,anchor.x,anchor.y,anchor.z,CbVfx.ASCENT,0,Zanshin.duration(12,flow),1);
        if(Diag.enabled())Diag.log("[MZSUPER] "+(tide?"Tide":"Misogi")+" form="+form+" spent="+spent+" damage="+damage+" flow="+flow);
    }

    void cancel(){fx.discard();}

    private double clock(){return (level.getGameTime()-start)*(fast?1.25:1);}
    boolean protects(ServerPlayer p){
        return p.level()==level && clock()<(tide?12:30);
    }

    boolean tick(ServerPlayer p){
        if(level!=p.level()){cancel();return true;}
        long age=level.getGameTime()-start;
        double t=clock();
        if(age>=duration)return true;
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        if(p.position().distanceToSqr(anchor)>.04){
            if(p.position().distanceToSqr(anchor)>16 || !level.noCollision(p,p.getBoundingBox().move(anchor.subtract(p.position())))){
                cancel();return true;
            }
            p.teleportTo(anchor.x,anchor.y,anchor.z);
        }
        if(tide){
            pushes.removeIf(k->k.advance(p));
            if(t>=12 && t<16){
                if(!fired){fired=true;Malzeno.sound(p,"minecraft:entity.warden.sonic_boom");}
                sweep(p);
            }
        }else{
            if(!warped && t>=4){warped=true;warp(p);}
            if(!landed && t>=20){
                landed=true;
                boolean execute=false;
                if(locked!=null && level.getEntity(locked) instanceof LivingEntity e && valid(p,e) && inside(e)){
                    boolean boss=e.getType().is(Tags.EntityTypes.BOSSES)
                            || e.getType()==EntityType.ENDER_DRAGON || e.getType()==EntityType.WITHER;
                    execute=SuperMotion.execute(e instanceof Player,boss,e.getHealth(),e.getMaxHealth(),maxHealth,pure,fast);
                }
                for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(anchor,anchor).inflate(12.01),
                        x->valid(p,x)&&inside(x))){
                    Malzeno.extinctionHit(p,e,damage,execute && e.getUUID().equals(locked));
                }
            }
        }
        return false;
    }

    private boolean inside(LivingEntity e){return Malzeno.sphereTouches(anchor,12,e.getBoundingBox());}

    private static boolean valid(ServerPlayer p,LivingEntity e){
        return Combat.hostile(p,e) && !e.isSpectator() && !e.isInvulnerable()
                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && !(e instanceof TamableAnimal pet && pet.isOwnedBy(p))
                && (!(e instanceof Player other) || (!other.isCreative() && p.server.isPvpAllowed()));
    }

    private boolean clear(ServerPlayer p,Vec3 from,Vec3 to){
        return level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()==HitResult.Type.MISS;
    }

    private void warp(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle();
        var targets=level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(20),
                e->valid(p,e) && p.distanceToSqr(e)<=400 && p.hasLineOfSight(e)
                        && e.getBoundingBox().getCenter().subtract(eye).dot(look)>0);
        targets.sort(Comparator.comparingDouble((LivingEntity e)->
                -e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))
                .thenComparingDouble(e->p.distanceToSqr(e)));
        for(var e:targets){
            Vec3 back=p.position().subtract(e.position()).multiply(1,0,1).normalize();
            if(back.lengthSqr()<.01)back=Vec3.directionFromRotation(0,p.getYRot()).scale(-1);
            double gap=(p.getBbWidth()+e.getBbWidth())*.5+.12;
            for(float angle:new float[]{0,.55f,-.55f,1.05f,-1.05f}){
                Vec3 dest=e.position().add(back.yRot(angle).scale(gap));
                AABB box=p.getBoundingBox().move(dest.subtract(p.position()));
                if(!level.hasChunkAt(BlockPos.containing(dest)) || !level.getWorldBorder().isWithinBounds(box)
                        || box.minY<level.getMinBuildHeight() || box.maxY>level.getMaxBuildHeight()
                        || !level.noCollision(p,box) || !clear(p,eye,dest.add(0,p.getEyeHeight(),0))
                        || !clear(p,dest.add(0,p.getEyeHeight(),0),e.getEyePosition()))continue;
                locked=e.getUUID();
                anchor=dest;
                p.teleportTo(dest.x,dest.y,dest.z);
                return;
            }
        }
    }

    private void sweep(ServerPlayer p){
        Vec3 dir=p.getLookAngle(),origin=p.position().add(0,1.5,0);
        Vec3 right=Vec3.directionFromRotation(0,p.getYRot()+90);
        Vec3 center=origin.add(dir.scale(7.5));
        Vec3[] axes={right,dir.cross(right).normalize(),dir};
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(8.6),
                x->!hits.contains(x.getUUID()) && valid(p,x))){
            if(!intersects(center,axes,e.getBoundingBox()))continue;
            hits.add(e.getUUID());
            if(Malzeno.extinctionHit(p,e,damage,false) && e.isAlive()){
                pushes.add(new Knock(e,dir));
            }
        }
    }

    // Separating axes for a 7 x 3 x 15 rotating box against each entity AABB.
    private static boolean intersects(Vec3 center,Vec3[] axes,AABB b){
        Vec3 d=b.getCenter().subtract(center);
        for(Vec3 a:axes)if(apart(d,a,axes,b))return false;
        for(Vec3 w:List.of(new Vec3(1,0,0),new Vec3(0,1,0),new Vec3(0,0,1))){
            if(apart(d,w,axes,b))return false;
            for(Vec3 a:axes)if(apart(d,w.cross(a),axes,b))return false;
        }
        return true;
    }

    private static boolean apart(Vec3 d,Vec3 n,Vec3[] axes,AABB b){
        double radius=(Math.abs(n.x)*b.getXsize()+Math.abs(n.y)*b.getYsize()+Math.abs(n.z)*b.getZsize())*.5;
        return Math.abs(d.dot(n))>radius+3.5*Math.abs(n.dot(axes[0]))+
                1.5*Math.abs(n.dot(axes[1]))+7.5*Math.abs(n.dot(axes[2]))+1e-7;
    }

    private final class Knock {
        final LivingEntity e;
        Vec3 dir;
        int steps;
        Knock(LivingEntity target,Vec3 direction){e=target;dir=direction;}
        boolean advance(ServerPlayer p){
            if(e.level()!=level || !valid(p,e) || e.isPassenger())return true;
            if(e.onGround() && dir.y<0 && dir.horizontalDistanceSqr()>.001)
                dir=dir.multiply(1,0,1).normalize();
            Vec3 before=e.position(),step=dir.scale(1.75);
            e.setDeltaMovement(Vec3.ZERO);
            e.move(MoverType.SELF,step);
            Vec3 moved=e.position().subtract(before);
            if(e instanceof ServerPlayer target)target.connection.teleport(e.getX(),e.getY(),e.getZ(),e.getYRot(),e.getXRot());
            boolean wall=moved.horizontalDistance()+.02<step.horizontalDistance()
                    || (step.y>.01 && moved.y+.02<step.y) || (step.y<-.01 && moved.y>step.y+.02);
            if(wall){
                var type=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DamageTypesCB.SKILL);
                e.hurt(new net.minecraft.world.damagesource.DamageSource(type,p),rock);
            }
            return wall || ++steps>=4;
        }
    }
}
