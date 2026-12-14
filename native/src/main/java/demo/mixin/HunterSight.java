package demo.mixin;

import demo.Passives;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class HunterSight {
    @Inject(method="shouldEntityAppearGlowing",at=@At("RETURN"),cancellable=true)
    private void highlightWounded(Entity entity,CallbackInfoReturnable<Boolean> result){
        if(result.getReturnValueZ() || !(entity instanceof LivingEntity target) || !target.isAlive() || target.getHealth()>=target.getMaxHealth()*.15f)return;
        var player=Minecraft.getInstance().player;
        if(player==null||player==target||player.distanceToSqr(target)>1024||target.isInvisibleTo(player))return;
        if(Passives.hasHunterInstinct(player) && player.hasLineOfSight(target))result.setReturnValue(true);
    }
}
