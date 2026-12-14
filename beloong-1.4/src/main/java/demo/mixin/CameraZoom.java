package demo.mixin;
import demo.FormIds;

import demo.ClientOffsets;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第三人称相机拉远（只对爵银龙生效）。
 * 方法名在开发环境(Mojmap)与运行时(SRG)不同，两个都写上并 require=0：
 * 匹配不到就跳过，绝不因为一个增强功能让游戏起不来。
 */
@Mixin(value=net.minecraft.client.Camera.class,remap=false)
public class CameraZoom {
    @Inject(method="getMaxZoom(D)F",at=@At("RETURN"),remap=false,require=0)
    private void mzZoomMojmap(double dist,CallbackInfoReturnable<Float> cir){apply(cir);}

    @Inject(method="m_90587_(D)F",at=@At("RETURN"),remap=false,require=0)
    private void mzZoomSrg(double dist,CallbackInfoReturnable<Float> cir){apply(cir);}

    private static void apply(CallbackInfoReturnable<Float> cir){
        Entity e=Minecraft.getInstance().getCameraEntity();
        if(!(e instanceof Player p))return;
        var h=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p);
        if(h==null||!h.isDragon()||!FormIds.owns(h.speciesId()))return;
        // DS 只对“比正常人小”的玩家缩相机，体型 >1 的一律不管。
        // 龙会随成长变大，所以这里按体型线性放大，保证相机和主体保持固定比例。
        float body=FormIds.isMaiden(p)?1f:p.getScale();
        // 成长加成只对体型 >1 的部分生效，幼龙(<=1)完全不受影响
        double grown=Math.max(0.0f,body-1.0f);
        double mult=ClientOffsets.zoom()*Math.max(1.0f,body)*(1.0+ClientOffsets.growthBoost()*grown);
        // 成长过了阈值就再统一退一档
        double g=0;try{g=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p).getGrowth();}catch(Throwable t){}
        if(g>=ClientOffsets.grownThreshold())mult*=ClientOffsets.grownZoom();
        if(Math.abs(mult-1.0)<1e-4)return;
        cir.setReturnValue((float)(cir.getReturnValueF()*mult));
    }
}
