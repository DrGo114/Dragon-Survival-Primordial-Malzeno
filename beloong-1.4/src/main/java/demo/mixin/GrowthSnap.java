package demo.mixin;
import demo.FormIds;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 形态切换/大跨度成长时，避免客户端从旧 visualGrowth 慢慢缩回来。 */
@Mixin(value=DragonStateHandler.class, remap=false)
public abstract class GrowthSnap {
    @Shadow private double visualGrowth;
    @Shadow private double visualGrowthLastTick;

    @Inject(method="lerpGrowth", at=@At("HEAD"), remap=false)
    private void mzSnapLerp(Player player,CallbackInfo ci){
        var h=DragonStateProvider.getData(player);
        if(!FormIds.owns(h.speciesId()))return;
        double g=h.getGrowth();
        if(Math.abs(visualGrowth-g)>100.0){
            visualGrowth=g;
            visualGrowthLastTick=g;
        }
    }

    @Inject(method="setGrowth(Lnet/minecraft/world/entity/player/Player;DZ)V", at=@At("TAIL"), remap=false)
    private void mzSnapGrowth(Player player,double growth,boolean sync,CallbackInfo ci){
        if(FormIds.owns(player)&&Math.abs(visualGrowth-growth)>40.0){
            visualGrowth=growth;
            visualGrowthLastTick=growth;
        }
    }
}
