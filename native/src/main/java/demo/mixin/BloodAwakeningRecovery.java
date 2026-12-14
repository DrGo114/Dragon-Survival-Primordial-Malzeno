package demo.mixin;

import demo.BloodAwakening;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = LivingEntity.class, remap = false)
abstract class BloodAwakeningRecovery {
    @Redirect(method = "heal", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void malzeno$recordHealedHealth(LivingEntity entity, float requested) {
        float before = entity.getHealth();
        entity.setHealth(requested);
        BloodAwakening.recordRecovery(entity, entity.getHealth() - before);
    }
}
