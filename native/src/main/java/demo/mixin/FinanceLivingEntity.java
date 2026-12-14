package demo.mixin;

import demo.BloodAwakening;
import demo.Finance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class FinanceLivingEntity {
    @Unique private boolean mzDefaultedTotem;

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"))
    private void mzSnapshotCredit(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        mzDefaultedTotem = Finance.creditDefault((LivingEntity) (Object) this);
    }

    @ModifyArg(method = "checkTotemDeathProtection", index = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private MobEffectInstance mzReduceTotemRewards(MobEffectInstance effect) {
        if (mzDefaultedTotem) Finance.changeDuration(effect, Math.max(1, effect.getDuration() / 2));
        return effect;
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
    private void mzClearCreditSnapshot(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        mzDefaultedTotem = false;
    }

    @Unique private float mzAbsorptionBeforeSet;

    @Inject(method = "setAbsorptionAmount", at = @At("HEAD"))
    private void mzCaptureAbsorption(float requested, CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player) mzAbsorptionBeforeSet = player.getAbsorptionAmount();
    }

    @Inject(method = "setAbsorptionAmount", at = @At("RETURN"))
    private void mzCountNewAbsorption(float requested, CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player) {
            BloodAwakening.recordRecovery(player, player.getAbsorptionAmount() - mzAbsorptionBeforeSet);
        }
    }

    @ModifyVariable(method = "setAbsorptionAmount", at = @At("HEAD"), argsOnly = true)
    private float mzReduceNewAbsorption(float requested) {
        LivingEntity living = (LivingEntity) (Object) this;
        float current = living.getAbsorptionAmount();
        return requested > current && Finance.inflation(living) ? current + (requested - current) * .5f : requested;
    }
}
