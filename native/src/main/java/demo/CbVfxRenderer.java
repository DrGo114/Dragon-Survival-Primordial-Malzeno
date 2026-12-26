package demo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** 立体超杀特效渲染。面片/球体全部用世界坐标，不随玩家移动。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public class CbVfxRenderer extends EntityRenderer<CbVfx> {
    private static final int FULL=0xF000F0;
    private static final ResourceLocation BLANK=ResourceLocation.fromNamespaceAndPath("malzeno","textures/vfx/blank.png");

    public CbVfxRenderer(EntityRendererProvider.Context ctx){super(ctx);}

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Assets.vfx(),CbVfxRenderer::new);
    }
    @Override public ResourceLocation getTextureLocation(CbVfx e){return BLANK;}

    private static ResourceLocation frame(String dir,int frame){
        return ResourceLocation.fromNamespaceAndPath("malzeno","textures/vfx/"+dir+"/f"+String.format(java.util.Locale.ROOT,"%02d",frame+1)+".png");
    }
    /** 按 24fps 从 20tps 推帧，封顶。 */
    private static int frameAt(CbVfx e,float partial,int count){
        float t=(e.tickCount+partial)/20f;
        int f=(int)(t*24f);
        return Math.max(0,Math.min(count-1,f));
    }

    private static ResourceLocation particleTex(String name,int frame){
        return ResourceLocation.fromNamespaceAndPath("malzeno","textures/particle/"+name+"_"+String.format(java.util.Locale.ROOT,"%02d",frame)+".png");
    }
    /** 沿视线排列多枚自家圆形音波帧，按顺序播放，形成监守者式音波炮。 */
    private static void drawSonicBeam(CbVfx e,float partial,PoseStack pose,MultiBufferSource buffers){
        float len=Math.max(1f,e.length());
        int n=Math.max(4,Math.min(14,(int)Math.ceil(len/1.55)));
        float size=Math.max(.35f,e.scale());
        int base=frameAt(e,partial,13);
        Vec3 dir=Vec3.directionFromRotation(e.getXRot(),e.getYRot());
        for(int i=0;i<n;i++){
            float t=(i+1f)/(n+1f);
            Vec3 at=new Vec3(e.getX(),e.getY(),e.getZ()).add(dir.scale(len*t));
            pose.pushPose();
            pose.translate(at.x-e.getX(),at.y-e.getY(),at.z-e.getZ());
            drawBillboard(pose,buffers,particleTex("blood_sonic_boom",base),size,235);
            pose.popPose();
        }
    }

    private static ResourceLocation chargeTex(String name){
        return ResourceLocation.fromNamespaceAndPath("malzeno","textures/vfx/charge_moves/"+name+".png");
    }
    private static ResourceLocation chargeFrame(String name,int frame){
        return ResourceLocation.fromNamespaceAndPath("malzeno",
                "textures/vfx/charge_moves/"+name+"_"+String.format(java.util.Locale.ROOT,"%02d",frame)+".png");
    }
    private static int frameAtFps(CbVfx e,float partial,int count,float fps){
        float t=(e.tickCount+partial)/20f;
        int f=(int)(t*fps);
        return Math.max(0,Math.min(count-1,f));
    }
    /** 46P 双螺旋：按实体朝向绕局部轴画两条带子。 */
    private static void drawHelix(CbVfx e,float partial,PoseStack pose,MultiBufferSource buffers){
        ResourceLocation tex=chargeTex("fx_46p_helix_strip");
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
        float time=(e.tickCount+partial)/20f;
        int seg=48;
        float len=2.2f, front=.30f, mid=.65f, tail=.40f, width=.14f;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        Matrix4f m=pose.last().pose();
        for(int strand=0;strand<2;strand++){
            double phase=strand*Math.PI+time*4*Math.PI*2;
            for(int i=0;i<seg;i++){
                float t0=i/(float)seg, t1=(i+1)/(float)seg;
                float r0=profile(t0,front,mid,tail), r1=profile(t1,front,mid,tail);
                double a0=phase+t0*Math.PI*2*2.5, a1=phase+t1*Math.PI*2*2.5;
                float x0=(float)Math.cos(a0)*r0,z0=(float)Math.sin(a0)*r0;
                float x1=(float)Math.cos(a1)*r1,z1=(float)Math.sin(a1)*r1;
                float y0=(t0-.5f)*len,y1=(t1-.5f)*len;
                // 两条边，沿切线近似扩张
                float nx0=(float)-Math.sin(a0)*width*.5f,nz0=(float)Math.cos(a0)*width*.5f;
                float nx1=(float)-Math.sin(a1)*width*.5f,nz1=(float)Math.cos(a1)*width*.5f;
                float u0=(float)i/seg*3f,u1=(float)(i+1)/seg*3f;
                quad(vc,m,x0-nx0,y0,z0-nz0,x0+nx0,y0,z0+nz0,
                        x1+nx1,y1,z1+nz1,x1-nx1,y1,z1-nz1,u0,u1,210);
            }
        }
        pose.popPose();
    }
    private static float profile(float t,float front,float mid,float tail){
        if(t<.25f)return front+(mid-front)*(t/.25f);
        if(t>.75f)return mid+(tail-mid)*((t-.75f)/.25f);
        return mid;
    }
    private static void quad(VertexConsumer vc,Matrix4f m,
            float ax,float ay,float az,float bx,float by,float bz,
            float cx,float cy,float cz,float dx,float dy,float dz,
            float u0,float u1,int alpha){
        vertex(vc,m,ax,ay,az,u0,1,alpha);vertex(vc,m,bx,by,bz,u0,0,alpha);
        vertex(vc,m,cx,cy,cz,u1,0,alpha);vertex(vc,m,dx,dy,dz,u1,1,alpha);
    }

    @Override public void render(CbVfx e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(e.tickCount>e.life()+2)return;
        int k=e.kind(),v=e.variant();
        switch(k){
            case CbVfx.TIDE,CbVfx.MISOGI,CbVfx.ASCENT -> SuperFx.render(e,partial,pose,buffers);
            case CbVfx.GEYSER->{
                int f=frameAt(e,partial,18);
                String base=v==1?"vfx_geyser_blood/base":"vfx_geyser_pure/rgba";
                String glow=v==1?"vfx_geyser_blood/glow":null;
                float half=e.scale()*0.5f;
                drawCrossPlanes(pose,buffers,frame(base,f),half,15f,false);
                if(glow!=null)drawCrossPlanes(pose,buffers,frame(glow,f),half,15f,true);
            }
            case CbVfx.CROSS->{
                int f=frameAt(e,partial,8);
                String dir=v==1?"vfx_cross_flash_blood/rgba":"vfx_cross_flash_pure/rgba";
                drawBillboard(pose,buffers,frame(dir,f),e.scale());
            }
            case CbVfx.NUKE->{
                int f=frameAt(e,partial,24);
                float grow=Math.min(1f,(e.tickCount+partial)/6f);
                float r=e.scale()*grow;
                var cam=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                boolean inside=cam.distanceToSqr(e.getX(),e.getY(),e.getZ())<r*r;
                String dir=v==1?"vfx_nuclear_blood/base":"vfx_nuclear_pure/rgba";
                int alpha=inside?120:235;
                drawSphere(pose,buffers,frame(dir,f),r,false,inside,alpha);
                if(v==1&&!inside)drawSphere(pose,buffers,frame("vfx_nuclear_blood/glow",f),r*1.01f,true,false,235);
            }
            case CbVfx.RING->{
                int f=frameAt(e,partial,4);
                drawGround(pose,buffers,frame("vfx_ground_ring/rgba",f),e.scale()*Math.min(1f,(e.tickCount+partial)/8f));
            }
            case CbVfx.SONIC->{
                int f=frameAt(e,e.life(),4);
                drawBillboard(pose,buffers,frame("vfx_sonic_entry/rgba",f),e.scale());
            }
            case CbVfx.SONIC_BEAM->drawSonicBeam(e,partial,pose,buffers);
            case CbVfx.CHARGE->{
                int f=(int)((e.tickCount+partial)/20f*24f)%8;
                String dir=v==1?"vfx_charge_blood/rgba":"vfx_charge_pure/rgba";
                drawBillboard(pose,buffers,frame(dir,f),e.scale());
            }
            case CbVfx.ARC->{
                int f=(int)((e.tickCount+partial)/20f*24f)%8;
                String dir=v==1?"vfx_charge_blood/rgba":"vfx_charge_pure/rgba";
                int a=Math.max(40,235-(e.tickCount*20));
                drawBillboard(pose,buffers,frame(dir,f),e.scale(),a);
            }
            case CbVfx.AIRBURST -> {
                float grow = Math.min(1f, (e.tickCount + partial) / 5f);
                drawBillboard(pose, buffers, chargeFrame("fx_charge_airburst", frameAtFps(e, partial, 8, 32)),
                        e.scale() * (0.35f + 0.65f * grow), 220);
            }
            case CbVfx.SPEEDLINE -> drawBillboard(pose, buffers,
                    chargeFrame("fx_charge_speedline", frameAtFps(e, partial, 6, 32)), e.scale(), 200);
            case CbVfx.GROUND_RING -> {
                float grow = Math.min(1f, (e.tickCount + partial) / 8f);
                drawGround(pose, buffers, chargeFrame("fx_28k_ground_ring", frameAtFps(e, partial, 8, 24)),
                        e.scale() * (0.35f + 0.65f * grow));
            }
            case CbVfx.DIVE_CONE -> drawBillboard(pose, buffers,
                    chargeTex("fx_28k_dive_cone_tex"), e.scale(), 170);
            case CbVfx.NOSE_CONE -> drawBillboard(pose, buffers,
                    chargeTex("fx_46p_nose_cone_tex"), e.scale(), 180);
            case CbVfx.HELIX -> drawHelix(e, partial, pose, buffers);
            case CbVfx.VERTICAL_SLASH -> drawVerticalSlash(pose, buffers, e.scale());
            case CbVfx.SPARK->drawBillboard(pose,buffers,frame("vfx_energy_spark/rgba",0),e.scale());
            case CbVfx.GLOW->drawBillboard(pose,buffers,frame("vfx_energy_glow/rgba",0),e.scale());
            default->{}
        }
    }

    private static void drawBillboard(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float size){drawBillboard(pose,buffers,tex,size,235);}
    private static void drawBillboard(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float size,int alpha){
        var cam=Minecraft.getInstance().gameRenderer.getMainCamera();
        pose.pushPose();
        pose.mulPose(cam.rotation());
        Matrix4f m=pose.last().pose();
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
        float s=size;
        vertex(vc,m,-s,-s,0,0.0f,1.0f,alpha);
        vertex(vc,m,-s, s,0,0.0f,0.0f,alpha);
        vertex(vc,m, s, s,0,1.0f,0.0f,alpha);
        vertex(vc,m, s,-s,0,1.0f,1.0f,alpha);
        pose.popPose();
    }

    /** 两张垂直交叉的面片，底边贴地。 */
    private static void drawCrossPlanes(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float halfWidth,float height,boolean emissive){
        var rt=emissive?RenderType.entityTranslucentEmissive(tex):RenderType.entityTranslucent(tex);
        for(int i=0;i<2;i++){
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i*90f));
            Matrix4f m=pose.last().pose();
            VertexConsumer vc=buffers.getBuffer(rt);
            vertex(vc,m,-halfWidth,0,0,0,1);
            vertex(vc,m,-halfWidth,height,0,0,0);
            vertex(vc,m, halfWidth,height,0,1,0);
            vertex(vc,m, halfWidth,0,0,1,1);
            pose.popPose();
        }
    }

    /** 横躺在地面的圆盘。 */
    /** 竖直剑气：始终面向镜头的细长光柱，避免刀光贴图在尾巴上歪 90°。 */
    private static void drawVerticalSlash(PoseStack pose, MultiBufferSource buffers, float height) {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        pose.pushPose();
        pose.mulPose(cam.rotation());
        Matrix4f m = pose.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(BLANK));
        float w = Math.max(0.06f, height * 0.025f);
        float h = height;
        // 外层淡青光晕
        quad(vc, m, -w, -h, 0, w, -h, 0, w, h, 0, -w, h, 0, 0, 1, 75);
        // 内层亮白剑芯
        float cw = w * 0.42f;
        VertexConsumer core = buffers.getBuffer(RenderType.entityTranslucentEmissive(BLANK));
        quad(core, m, -cw, -h * 0.94f, 0, cw, -h * 0.94f, 0, cw, h * 0.94f, 0, -cw, h * 0.94f, 0, 0, 1, 240);
        pose.popPose();
    }

    private static void drawGround(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float r){
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(-90f));
        Matrix4f m=pose.last().pose();
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
        vertex(vc,m,-r,-r,0,0,1);
        vertex(vc,m,-r, r,0,0,0);
        vertex(vc,m, r, r,0,1,0);
        vertex(vc,m, r,-r,0,1,1);
        pose.popPose();
    }

    // ---- 球体 ----
    private static List<float[]> V;
    private static List<int[]> F;
    private static boolean loaded;

    private static synchronized void load(){
        if(loaded)return;
        loaded=true;V=new ArrayList<>();F=new ArrayList<>();
        try(var in=CbVfxRenderer.class.getResourceAsStream("/assets/malzeno/models/vfx/mesh_energy_sphere.obj")){
            if(in==null)return;
            var br=new BufferedReader(new InputStreamReader(in));
            String line;
            while((line=br.readLine())!=null){
                line=line.trim();
                if(line.startsWith("v ")){
                    String[] p=line.split("\\s+");
                    V.add(new float[]{Float.parseFloat(p[1]),Float.parseFloat(p[2]),Float.parseFloat(p[3])});
                }else if(line.startsWith("f ")){
                    String[] p=line.split("\\s+");
                    int[] idx=new int[p.length-1];
                    for(int i=1;i<p.length;i++){
                        String s=p[i];
                        int slash=s.indexOf('/');
                        if(slash>=0)s=s.substring(0,slash);
                        int v=Integer.parseInt(s);idx[i-1]=v>0?v-1:V.size()+v;
                    }
                    F.add(idx);
                }
            }
        }catch(Exception ignored){}
    }

    private static void drawSphere(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float r,boolean emissive,boolean inside,int alpha){
        load();
        if(V.isEmpty())return;
        pose.pushPose();
        pose.scale(r,r,r);
        Matrix4f m=pose.last().pose();
        VertexConsumer vc=buffers.getBuffer(emissive?RenderType.entityTranslucentEmissive(tex):RenderType.entityTranslucent(tex));
        for(int[] f0:F){
            int[] f=f0;
            if(inside){f=new int[f0.length];for(int q=0;q<f0.length;q++)f[q]=f0[f0.length-1-q];}
            int[] quad={f[0],f[1],f[2],f[2]};
            for(int i:quad){
                float[] p=V.get(i);
                double u=(Math.atan2(p[2],p[0])/(2*Math.PI))+0.5;
                double v=0.5-Math.asin(Math.max(-1,Math.min(1,p[1])))/Math.PI;
                float nx=inside?-p[0]:p[0],ny=inside?-p[1]:p[1],nz=inside?-p[2]:p[2];
                vc.addVertex(m,p[0],p[1],p[2]).setColor(255,255,255,alpha)
                  .setUv((float)u,(float)v).setUv1(0,10).setLight(FULL).setNormal(nx,ny,nz);
            }
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer vc,Matrix4f m,float x,float y,float z,float u,float v){vertex(vc,m,x,y,z,u,v,235);}
    static void vertex(VertexConsumer vc,Matrix4f m,float x,float y,float z,float u,float v,int alpha){
        vc.addVertex(m,x,y,z).setColor(255,255,255,alpha).setUv(u,v).setUv1(0,10).setLight(FULL).setNormal(0,0,1);
    }
}
