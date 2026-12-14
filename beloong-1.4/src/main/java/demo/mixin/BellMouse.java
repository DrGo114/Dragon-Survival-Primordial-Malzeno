package demo.mixin;

import demo.BellInput;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value=MouseHandler.class,remap=false)
abstract class BellMouse {
    @ModifyArgs(method="turnPlayer",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void malzeno$reverse(Args args) {
        if(BellInput.reversed()){
            args.set(0,-(double)args.get(0));
            args.set(1,-(double)args.get(1));
        }
    }
}

