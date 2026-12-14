package demo.mixin;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import demo.SharedGrowth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import by.dragonsurvivalteam.dragonsurvival.registry.DSModifiers;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=DSModifiers.class,remap=false)
abstract class MaidenAttributes {
    @Redirect(method="updateGrowthModifiers",at=@At(value="INVOKE",
        target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/stage/DragonStage;applyModifiers(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private static void malzeno$stageStats(DragonStage stage,LivingEntity entity,double localGrowth) {
        stage.applyModifiers(entity,localGrowth);
        var age=((SharedGrowth.Clock)(Object)stage).malzeno$timeline();
        if (age!=null) age.applyStats(entity,localGrowth+stage.growthRange().min());
    }
}
