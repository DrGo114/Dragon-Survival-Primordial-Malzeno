package demo.mixin;
import demo.WingEffects;
import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DragonRenderer.class,remap=false)
abstract class WingEffectsInstall {
    @Inject(method="<init>",at=@At("RETURN"))
    private void mzWingFx(CallbackInfo ci) {
        DragonRenderer renderer=(DragonRenderer)(Object)this;
        renderer.addRenderLayer(WingEffects.install(renderer));
    }
}
