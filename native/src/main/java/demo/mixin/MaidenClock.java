package demo.mixin;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import demo.SharedGrowth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.core.RegistryAccess;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=DragonStage.class,remap=false)
abstract class MaidenClock implements SharedGrowth.Clock {
    @Unique private volatile SharedGrowth.Timeline malzeno$age;
    public void malzeno$setTimeline(SharedGrowth.Timeline timeline) { malzeno$age=timeline; }
    public SharedGrowth.Timeline malzeno$timeline() { return malzeno$age; }

    @Inject(method="update",at=@At("TAIL"))
    private static void malzeno$bind(RegistryAccess registry,CallbackInfo ci) {
        SharedGrowth.bind(registry);
    }

    @Inject(method="ticksUntilGrown",at=@At("HEAD"),cancellable=true)
    private void malzeno$duration(CallbackInfoReturnable<Integer> cir) {
        if (malzeno$age!=null) cir.setReturnValue(malzeno$age.duration());
    }
}
