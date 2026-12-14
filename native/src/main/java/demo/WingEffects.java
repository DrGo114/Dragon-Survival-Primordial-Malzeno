package demo;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer;
import com.mojang.blaze3d.vertex.*;
import com.google.gson.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.event.GeoRenderEvent;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

public final class WingEffects extends GeoRenderLayer<DragonEntity> {
    private record Flash(float start,float life,ResourceLocation texture,float width,float height,float u,float v,float fps,int frames,String mode){}
    private final Map<String,Map<String,List<Flash>>> clips=new HashMap<>();
    public static WingEffects install(DragonRenderer renderer){return new WingEffects(renderer);}
    private WingEffects(DragonRenderer renderer){
        super(renderer);
        Diag.log("[MZCLIP] WingEffects layer constructed");
        try(var in=new java.io.InputStreamReader(WingEffects.class.getResourceAsStream("/assets/malzeno/fx/clips.json"),java.nio.charset.StandardCharsets.UTF_8)){
            JsonParser.parseReader(in).getAsJsonObject().asMap().forEach((name,bones)->{
                Map<String,List<Flash>> track=new HashMap<>();
                bones.getAsJsonObject().asMap().forEach((bone,events)->{
                    List<Flash> list=new ArrayList<>();
                    for(var item:events.getAsJsonArray()){
                        var a=item.getAsJsonArray();
                        list.add(new Flash(a.get(0).getAsFloat(),a.get(1).getAsFloat(),ResourceLocation.parse("malzeno:textures/fx/"+a.get(2).getAsString()+".png"),a.get(3).getAsFloat(),a.get(4).getAsFloat(),a.get(5).getAsFloat(),a.get(6).getAsFloat(),a.get(7).getAsFloat(),a.get(8).getAsInt(),a.size()>9?a.get(9).getAsString():"emitter_transform_xy"));
                    }
                    track.put(bone,list);
                });clips.put(name,track);
            });
        }catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
    }

    @Override public void render(PoseStack stack,DragonEntity dragon,BakedGeoModel model,RenderType type,MultiBufferSource buffers,VertexConsumer original,float partial,int light,int overlay){
        var player=dragon.getPlayer();if(player==null||!Malzeno.species(player).equals("malzeno:primordial"))return;
        String skin=player.hasEffect(Assets.BLOOD)?"blooderosion":player.hasEffect(Assets.AMALA)?"amala":null;
        // Glow 已由 FormGlow 统一绘制，这里只负责挂点面片
    }
    @Override public void renderForBone(PoseStack stack,DragonEntity dragon,GeoBone bone,RenderType type,MultiBufferSource buffers,VertexConsumer original,float partial,int light,int overlay){
        var p=dragon.getPlayer();if(p==null)return;
        var play=VisualSync.running.get(p.getId());if(play==null)return;
        if(Diag.enabled()) Diag.once("enter:"+p.getId()+":"+play.clip()+":"+play.tick(),"[MZCLIP] enter clip="+play.clip()+" entity="+p.getId());
        var track=clips.get(play.clip());
        if(track==null){if(Diag.enabled()) Diag.once("notrack:"+play.clip(),"[MZCLIP] no track for clip="+play.clip());return;}
        var list=track.get(bone.getName());
        if(list==null){
            if(!Diag.enabled())return;
            String nm=bone.getName();
            if(nm.contains("cross")||nm.contains("cres")||nm.startsWith("cs3_"))
                if(Diag.enabled()) Diag.once("bone:"+play.clip()+":"+nm,"[MZCLIP] see bone="+nm+" clip="+play.clip());
            return;
        }
        if(Diag.enabled()){
            float probe=(p.level().getGameTime()-play.tick()+partial)/20f;
            for(var frame:list){
                float age=probe-frame.start();
                if(age>=0 && age<frame.life()){
                    Diag.once("hit:"+p.getId()+":"+play.clip()+":"+bone.getName()+":"+play.tick(),
                            "[MZCLIP] hit bone="+bone.getName()+" clip="+play.clip()+" t="+probe);
                    break;
                }
            }
        }
        float time=(p.level().getGameTime()-play.tick()+partial)/20f;
        for(var f:list){
            float age=time-f.start();if(age<0||age>=f.life())continue;
            stack.pushPose();RenderUtil.translateToPivotPoint(stack,bone);
            if("ground_x".equals(f.mode()))stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90f));
            var buffer=buffers.getBuffer(RenderType.entityTranslucentEmissive(f.texture()));
            int frames=Math.max(1,f.frames());int frame=Math.min(frames-1,Math.max(0,(int)(age*f.fps())));float v=frame*f.v();
            int alpha=(int)(255*Math.min(1,(f.life()-age)/Math.min(.065f,f.life())));
            vertex(buffer,stack,-f.width(),-f.height(),0,v+f.v(),alpha);
            vertex(buffer,stack,f.width(),-f.height(),f.u(),v+f.v(),alpha);
            vertex(buffer,stack,f.width(),f.height(),f.u(),v,alpha);
            vertex(buffer,stack,-f.width(),f.height(),0,v,alpha);
            stack.popPose();buffers.getBuffer(type);
        }
    }
    private static void vertex(VertexConsumer buffer,PoseStack pose,float x,float y,float u,float v,int alpha){
        buffer.addVertex(pose.last(),x,y,0).setColor(255,255,255,alpha).setUv(u,v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(pose.last(),0,0,1);
    }
    @SubscribeEvent public static void meter(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event){
        if(HudV2.enabled)return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.options.hideGui||!Malzeno.species(mc.player).startsWith("malzeno:"))return;
        var gui=event.getGuiGraphics();int x=gui.guiWidth()/2-32,y=gui.guiHeight()-64;
        int m=Math.max(-100,Math.min(100,VisualSync.meter));
        // 轨道
        gui.blit(ResourceLocation.parse("malzeno:textures/hud/balance_track.png"),x,y,64,8,0,0,128,16,128,16);
        // 刻度条（贴在轨道下半部）
        gui.blit(ResourceLocation.parse("malzeno:textures/hud/ticks.png"),x,y+5,64,2,0,0,128,4,128,4);
        // 到达端点时的辉光：负端用血色、正端用金色
        if(m<=-100)gui.blit(ResourceLocation.parse("malzeno:textures/hud/negative_glow.png"),x,y,14,8,0,0,14,16,64,16);
        else if(m>=100)gui.blit(ResourceLocation.parse("malzeno:textures/hud/positive_glow.png"),x+50,y,14,8,50,0,14,16,64,16);
        // 游标
        int cx=x+(64-6)*(m+100)/200;
        gui.blit(ResourceLocation.parse("malzeno:textures/hud/balance_cursor.png"),cx,y-1,6,8,0,0,24,24,24,24);
        // 端点锁：表示数值已锁定，不能再涨
        if(Math.abs(m)>=100)gui.blit(ResourceLocation.parse("malzeno:textures/hud/lock.png"),cx,y-9,8,8,0,0,16,16,16,16);
    }
}
