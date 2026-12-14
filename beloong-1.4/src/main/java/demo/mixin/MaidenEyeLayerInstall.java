package demo.mixin;
import demo.MaidenEyes;
import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DragonRenderer.class,remap=false)
abstract class MaidenEyeLayerInstall {
    @Inject(method="<init>",at=@At("RETURN"))
    private void mzEyes(CallbackInfo ci) {
        DragonRenderer renderer=(DragonRenderer)(Object)this;
        renderer.addRenderLayer(new MaidenEyes(renderer));
    }
}
