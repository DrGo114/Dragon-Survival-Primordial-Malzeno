package demo.mixin;

import demo.SuperCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 灭亡之歌演出期间：第一人称抬高 5 格；第三人称抬高 5 格、沿视线后退 12 格。 */
@Mixin(value=Camera.class,remap=false)
abstract class CameraShift {
    @Shadow private Vec3 position;

    @Inject(method="setup",at=@At("RETURN"))
    private void mzShift(BlockGetter level,Entity entity,boolean detached,boolean thirdPerson,float partial,CallbackInfo ci){
        if(!SuperCamera.active)return;
        Vec3 pos=this.position;
        if(detached){
            org.joml.Vector3f look=((Camera)(Object)this).getLookVector();
            double hx=look.x,hz=look.z;
            double len=Math.sqrt(hx*hx+hz*hz);
            if(len<1e-4){hx=0;hz=1;}else{hx/=len;hz/=len;}
            double back=12.0;
            Vec3 cand=new Vec3(pos.x-hx*back,pos.y+6.0,pos.z-hz*back);
            // 镜头若被地形挤进龙身体范围，继续外推，避免整条龙被内壁“吃掉”
            var box=entity.getBoundingBox().inflate(3.0);
            for(int i=0;i<3&&box.contains(cand);i++){
                back+=6.0;
                cand=new Vec3(pos.x-hx*back,pos.y+6.0,pos.z-hz*back);
            }
            this.position=cand;
        }else{
            this.position=new Vec3(pos.x,pos.y+5.0,pos.z);
        }
    }
}
