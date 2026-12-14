package demo;

import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import java.util.*;
import org.joml.Vector3f;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public final class MaidenEyes extends GeoRenderLayer<DragonEntity> {
    private record Face(Vec3[] points,Vec3 center,EyeSettings style,int light){}
    private record Sample(Vec3 pos,double time){}
    private static final class Trail {
        final ArrayDeque<Sample> samples=new ArrayDeque<>();
        EyeSettings style;
    }
    private static final Map<Player,Face> frame=new IdentityHashMap<>();
    private static final Map<Player,Trail> trails=new IdentityHashMap<>();
    private static final Map<Player,Integer> suppressUntil=new WeakHashMap<>();
    private static boolean collecting;
    private static Object world;
    private static ResourceLocation white;
    public MaidenEyes(DragonRenderer renderer){super(renderer);}
    public static void forget(Player p){
        frame.remove(p); trails.remove(p);
        if(p!=null) suppressUntil.put(p,p.tickCount+3);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        frame.clear(); trails.clear(); suppressUntil.clear(); world=null; collecting=false;
    }
    @Override public void renderForBone(PoseStack pose, DragonEntity dragon,GeoBone bone,RenderType base,
            MultiBufferSource buffers,VertexConsumer ignored,float partial,int light,int overlay) {
        if(!collecting || bone.isHidden()) return;
        String name=bone.getName();
        boolean left=name.equals("LeftEyesBase");
        if(!left && !name.equals("RightEyesBase")) return;
        Player p=dragon.getPlayer();
        Minecraft mc=Minecraft.getInstance();
        if(p==null || p.level()!=world || !p.isAlive() || p.isInvisible() || !Malzeno.species(p).equals("malzeno:maiden")
            || (p==mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) return;
        String form=EyeState.get(p);
        if(!form.equals(left?"blood_erosion":"amala")) return;
        EyeSettings style=left?EyeSettings.BLOOD:EyeSettings.AMALA;
        if(!style.enabled() || bone.getCubes().size()!=3) return;
        // Both baked EyesBase groups have a smaller central pupil at index 2, with zero cube rotation.
        for(GeoQuad quad:bone.getCubes().get(2).quads()){
            if(quad==null || quad.direction()!=Direction.NORTH) continue;
            Vec3 camera=mc.gameRenderer.getMainCamera().getPosition();
            Vec3[] points=new Vec3[4];
            Vec3 sum=Vec3.ZERO;
            for(int i=0;i<4;i++){
                Vector3f v=new Vector3f(quad.vertices()[i].position());
                v.fma(0.0005f,quad.normal());
                pose.last().pose().transformPosition(v);
                points[i]=camera.add(v.x,v.y,v.z);
                sum=sum.add(points[i]);
            }
            frame.put(p,new Face(points,sum.scale(0.25),style,light));
            return;
        }
    }
    private static ResourceLocation white(){
        if(white==null){
            DynamicTexture texture=new DynamicTexture(1,1,false);
            texture.getPixels().setPixelRGBA(0,0,-1);
            texture.upload();
            white=Minecraft.getInstance().getTextureManager().register("malzeno_eye_white",texture);
        }
        return white;
    }
    @SubscribeEvent public static void stage(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){
            if(world!=mc.level){trails.clear();suppressUntil.clear();world=mc.level;}
            frame.clear();collecting=true;
        }
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        collecting=false;
        trails.keySet().retainAll(frame.keySet());
        if(frame.isEmpty() || mc.level==null) return;
        Vec3 camera=event.getCamera().getPosition();
        double now=(mc.level.getGameTime()+(double)event.getPartialTick().getGameTimeDeltaPartialTick(false))/20.0;
        var buffers=mc.renderBuffers().bufferSource();
        var emissive=RenderType.entityTranslucentEmissive(white());
        var lit=RenderType.entityTranslucent(white());
        for(var entry:frame.entrySet()){
            Face face=entry.getValue();
            EyeSettings style=face.style;
            var type=style.glow()?emissive:lit;
            var out=buffers.getBuffer(type);
            int light=style.glow()?LightTexture.FULL_BRIGHT:face.light;
            if(style.halo()) quad(out,face,1.42,0.12,light,camera);
            quad(out,face,1,1,light,camera);
            if(style.trail() && style.seconds()>0 && style.width()>0 &&
                    entry.getKey().tickCount>=suppressUntil.getOrDefault(entry.getKey(),0))
                ribbon(out,trails.computeIfAbsent(entry.getKey(),p->new Trail()),face,now,camera,light);
        }
        buffers.endBatch(emissive); buffers.endBatch(lit);
        frame.clear();
    }
    private static void quad(VertexConsumer out,Face face,double scale,double alpha,int light,Vec3 camera){
        for(Vec3 p:face.points)
            vertex(out,face.center.add(p.subtract(face.center).scale(scale)),camera,face.style,alpha,light);
    }
    private static void ribbon(VertexConsumer out,Trail trail,Face face,double now,Vec3 camera,int light){
        var points=trail.samples;
        var last=points.peekLast();
        if(trail.style!=face.style || (last!=null && (now<last.time || face.center.distanceToSqr(last.pos)>4))) points.clear();
        trail.style=face.style;
        while(!points.isEmpty() && now-points.getFirst().time>face.style.seconds()) points.removeFirst();
        last=points.peekLast();
        // Bound storage at high frame rates; still attach the live end to this frame's pupil.
        boolean temporary=last!=null && now-last.time<1.0/120.0;
        points.addLast(new Sample(face.center,now));
        Vec3 prevLeft=null,prevRight=null,prevSide=null;
        double prevAlpha=0;
        Sample previous=null;
        for(Sample sample:points){
            if(previous==null){previous=sample;continue;}
            Vec3 direction=sample.pos.subtract(previous.pos);
            Vec3 side=direction.cross(camera.subtract(sample.pos)).normalize();
            if(side.lengthSqr()<0.5){previous=sample;continue;}
            if(prevSide!=null && side.dot(prevSide)<0) side=side.scale(-1);
            double fade=1-(now-sample.time)/face.style.seconds();
            double w=face.style.width()*0.5;
            if(prevLeft==null){
                double f=1-(now-previous.time)/face.style.seconds();
                prevLeft=previous.pos.add(side.scale(w*f));prevRight=previous.pos.subtract(side.scale(w*f));prevAlpha=f*f*.72;
            }
            Vec3 left=sample.pos.add(side.scale(w*fade)), right=sample.pos.subtract(side.scale(w*fade));
            double alpha=fade*fade*.72;
            vertex(out,prevLeft,camera,face.style,prevAlpha,light);
            vertex(out,prevRight,camera,face.style,prevAlpha,light);
            vertex(out,right,camera,face.style,alpha,light);
            vertex(out,left,camera,face.style,alpha,light);
            prevLeft=left;prevRight=right;prevSide=side;prevAlpha=alpha;previous=sample;
        }
        if(temporary) points.removeLast();
    }
    private static void vertex(VertexConsumer out,Vec3 point,Vec3 camera,EyeSettings style,double alpha,int light){
        Vec3 p=point.subtract(camera);
        int rgb=style.color();
        out.addVertex((float)p.x,(float)p.y,(float)p.z)
            .setColor(channel(rgb>>16,style),channel(rgb>>8,style),channel(rgb,style),(int)(255*alpha))
            .setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0,1,0);
    }
    private static int channel(int rgb,EyeSettings s){return (int)Math.min(255,(rgb & 255)*s.brightness());}
}
