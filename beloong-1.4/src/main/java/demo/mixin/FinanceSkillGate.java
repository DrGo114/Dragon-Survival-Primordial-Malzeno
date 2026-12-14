package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.upgrade.ExperiencePointsUpgrade;
import demo.FinanceThrow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep Dragon Survival's manual purchase/refund flow and add the XP-level prerequisite to this card. */
@Mixin(value = ExperiencePointsUpgrade.class, remap = false)
public class FinanceSkillGate {
    @Inject(method = "canModifyLevel", at = @At("HEAD"), cancellable = true)
    private void mzRequireExperienceLevel(Player player, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type, CallbackInfoReturnable<Boolean> result) {
        if (!isFinanceCard(ability)) return;
        if (player instanceof ServerPlayer serverPlayer) FinanceThrow.restoreUnlock(serverPlayer);
        if (type == ExperiencePointsUpgrade.Type.UPGRADE && player.experienceLevel < FinanceThrow.REQUIRED_LEVEL) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "apply(Lnet/minecraft/server/level/ServerPlayer;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/upgrade/ExperiencePointsUpgrade$Type;)Z",
        at = @At("RETURN"))
    private void mzRecordPurchase(ServerPlayer player, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && isFinanceCard(ability)) FinanceThrow.recordUnlock(player, ability.level());
    }

    private static boolean isFinanceCard(DragonAbilityInstance ability) {
        return ability.location().getNamespace().equals("malzeno")
            && ability.location().getPath().equals(FinanceThrow.SKILL);
    }
}
