package demo.mixin;

import demo.ArcbladeDamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = LivingEntity.class, remap = false)
abstract class ArcbladeArmor {
    @ModifyArgs(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
    private void malzeno$applyArcbladePiercing(Args arguments) {
        arguments.set(3, ArcbladeDamageSource.effectiveArmor(arguments.get(2), arguments.get(3)));
    }
}
