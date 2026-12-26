package demo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import static demo.CbVfxRenderer.vertex;

/** World-space planes, with the same local forward axis as the server hit box. */
record SuperFx(PoseStack pose,MultiBufferSource buffers,String folder) {
    static void render(CbVfx e,float partial,PoseStack pose,MultiBufferSource buffers){
        boolean tide=e.kind()==CbVfx.TIDE, rise=e.kind()==CbVfx.ASCENT;
        float t=(e.tickCount+partial)*(e.life()<(tide?44:rise?12:50)?1.25f:1);
        var fx=new SuperFx(pose,buffers,tide?"scarlet_tide":"misogi_amala");
        pose.pushPose();
        if(tide){
            var owner=e.level().getEntity(e.owner());
            if(owner!=null){
                pose.translate(0,1.5,0);
                if(t<16 || Float.isNaN(e.tideYaw)){
                    e.tideYaw=owner.getViewYRot(partial);
                    e.tidePitch=owner.getViewXRot(partial);
                }
                pose.mulPose(Axis.YP.rotationDegrees(-e.tideYaw));
                pose.mulPose(Axis.XP.rotationDegrees(e.tidePitch));
                fx.cannon(t);
            }
        }else{
            pose.mulPose(Axis.YP.rotationDegrees(-Minecraft.getInstance().gameRenderer.getMainCamera().getYRot()));
            if(rise)fx.column(t/12,5,12);
            else fx.descent(t);
        }
        pose.popPose();
    }

    private void plane(String name,int frame,float x,float y,float w,float h,float fade){
        if(fade<=0)return;
        int a=(int)(255*Math.min(fade,1));
        var id=ResourceLocation.fromNamespaceAndPath("malzeno","textures/vfx/"+folder+"/"+name+"_0"+frame+".png");
        var vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(id));
        var m=pose.last().pose();
        vertex(vc,m,x,y,0,0,1,a);
        vertex(vc,m,x,y+h,0,0,0,a);
        vertex(vc,m,x+w,y+h,0,1,0,a);
        vertex(vc,m,x+w,y,0,1,1,a);
    }

    private void floor(String name,int frame,float w,float alpha){
        pose.pushPose();
        pose.translate(0,.075,0);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        plane(name,frame,-w/2,-w/2,w,w,alpha);
        pose.popPose();
    }

    private void cannon(float t){
        if(t>=44)return;
        for(int lane=-1;lane<=1;lane++){
            pose.pushPose();
            pose.translate(lane*2.33,0,.9);
            float r=.32f+Math.min(t/12,1)*1.6f;
            plane("mist",(int)t%8,-r,-r,r*2,r*2,Math.min(t/8,(25-t)/9));
            if(t>=12 && t<24){
                // Keep the impact bright for four ticks, then shed the core before the corona.
                float tail=Math.min(1,(24-t)/8);
                float core=1.18f*Math.min(1,(21-t)/5);
                float surge=2.14f+.32f*(1-tail);
                if(t<18)plane("flash",(int)((t-12)*2/3),-2.55f,-2.55f,5.1f,5.1f,(18-t)/3);
                pose.translate(0,0,-.9);
                for(int k=0;k<2;k++){
                    pose.pushPose();
                    pose.mulPose(Axis.ZP.rotationDegrees(90*k));
                    pose.mulPose(Axis.YP.rotationDegrees(-90));
                    plane("surge",(int)(2*t)%8,0,-surge,15,2*surge,tail);
                    if(core>0)plane("core",0,0,-core,15,2*core,Math.min(1,core));
                    plane("arc",(int)t%3,0,-2.45f,15,4.9f,.85f*tail*tail);
                    pose.popPose();
                }
            }
            pose.popPose();
        }
        for(int i=0;i<36;i++){
            float age=t-12-i%5;
            double phi=i*2.4+t*.12;
            float r=age<0?(12-t)*.22f:1+age*.08f;
            pose.pushPose();
            pose.translate((i%3-1)*2.33+r*Math.cos(phi),r*Math.sin(phi),age<0?1:Math.min(age*1.9,i%15+.5));
            pose.mulPose(Axis.ZP.rotation((float)phi));
            float s=i%2==0?.44f:.2f;
            plane(i%2==0?"swarm":"shard",(int)t%(i%2==0?6:3),-s,-s,2*s,2*s,(44-t)/24);
            pose.popPose();
        }
    }

    private void column(float f,float width,float height){
        if(f<0 || f>=1)return;
        for(int k=0;k<3;k++){
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(k*60));
            plane("pillar",(int)(8*f),-width/2,0,width,height,.8f);
            pose.popPose();
        }
    }

    private void descent(float t){
        if(t<5 || t>=50)return;
        floor("seal",0,Math.min(24,4+(t-5)*1.25f),Math.min((t-5)/8,(32-t)/10));
        if(t>=14 && t<20){
            float fall=(20-t)/6;
            for(int sign:new int[]{-1,1})
                plane("edge",(int)((t-14)*4/6),sign*.2f,14*fall*fall,sign*5,10,1);
        }
        if(t<16.66f)return;
        float age=t-16.66f;
        plane("star",0,-6,.2f-6,12,12,(6-age)/6);
        if(t<20)return;
        float dt=t-20;
        column(dt/11,9,25);
        floor("fault",0,24,(17-dt)/14);
        for(int i=0;i<3;i++)for(int sign:new int[]{-1,1}){
            float size=Math.min(1,.6f+dt*.16f)*(10-i);
            plane("pinion",i,-sign*size*.08f,4-i-size*.08f,sign*size,size*.5f,(9-dt)/4);
        }
        for(int i=0;i<48;i++){
            float u=dt/30, radius=(float)(1-Math.exp(-dt*.22))*(4+i%8);
            double theta=i*2.4+u*.65;
            pose.pushPose();
            pose.translate(radius*Math.sin(theta),.3+(i%7+2)*Math.sin(Math.PI*Math.sqrt(u)),radius*Math.cos(theta));
            pose.mulPose(Axis.ZP.rotation(i+u*4));
            if(i%3==0)plane("mote",0,-.2f,-.2f,.4f,.4f,2-2*u);
            else plane("plume",i%4,-.3f,-.6f,.6f,1.2f,2-2*u);
            pose.popPose();
        }
    }
}
