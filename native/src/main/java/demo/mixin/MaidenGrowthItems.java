package demo.mixin;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import demo.SharedGrowth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonGrowthHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=DragonGrowthHandler.class,remap=false)
abstract class MaidenGrowthItems {
    @Redirect(method="getGrowth",at=@At(value="INVOKE",
        target="Lby/dragonsurvivalteam/dragonsurvival/common/capability/DragonStateHandler;stageFromDesiredSize(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/core/Holder;"))
    private static Holder<DragonStage> malzeno$itemStage(DragonStateHandler h,Player player) {
        var stage=h.stageFromDesiredSize(player);
        var age=((SharedGrowth.Clock)(Object)stage.value()).malzeno$timeline();
        return age==null ? stage : age.itemStage(h.getDesiredGrowth());
    }
}
