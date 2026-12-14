package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.culling.Frustum;
import demo.SuperCamera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 龙模型比自身碰撞盒大得多，按包围盒做视锥剔除会整条龙闪没；这里直接放行。 */
@Mixin(value=EntityRenderDispatcher.class,remap=false,priority=2000)
abstract class DragonCull {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true,remap=false)
    private void mzShouldRender(Entity entity,Frustum frustum,double camX,double camY,double camZ,
                                CallbackInfoReturnable<Boolean> cir){
        if(entity instanceof DragonEntity){cir.setReturnValue(true);return;}
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(SuperCamera.active&&mc.player!=null&&entity==mc.player
                &&!mc.options.getCameraType().isFirstPerson()){
            cir.setReturnValue(true);
        }
    }
}
