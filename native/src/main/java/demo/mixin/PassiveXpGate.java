package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.upgrade.ExperiencePointsUpgrade;
import demo.PassiveExperience;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Selected passives express their configured experience costs in player levels. */
@Mixin(value = ExperiencePointsUpgrade.class, remap = false)
abstract class PassiveXpGate {
    @Shadow
    public abstract int getExperience(DragonAbilityInstance ability, ExperiencePointsUpgrade.Type type);

    @Inject(method = "canModifyLevel", at = @At("RETURN"), cancellable = true)
    private void malzeno$requireExperienceLevels(Player player, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && type == ExperiencePointsUpgrade.Type.UPGRADE
                && PassiveExperience.usesLevels(ability)
                && player.experienceLevel < -getExperience(ability, type)) {
            result.setReturnValue(false);
        }
    }

    @Redirect(method = "canModifyLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z"))
    private boolean malzeno$allowFreeUpgrade(Player recipient, Player player, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type) {
        return !PassiveExperience.usesLevels(ability) && recipient.hasInfiniteMaterials();
    }

    @Redirect(
        method = "apply(Lnet/minecraft/server/level/ServerPlayer;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/upgrade/ExperiencePointsUpgrade$Type;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;hasInfiniteMaterials()Z"))
    private boolean malzeno$allowFreeSettlement(ServerPlayer recipient, ServerPlayer player,
            DragonAbilityInstance ability, ExperiencePointsUpgrade.Type type) {
        return !PassiveExperience.usesLevels(ability) && recipient.hasInfiniteMaterials();
    }

    @Redirect(
        method = "apply(Lnet/minecraft/server/level/ServerPlayer;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/upgrade/ExperiencePointsUpgrade$Type;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;giveExperiencePoints(I)V"))
    private void malzeno$settleExperience(ServerPlayer recipient, int amount, ServerPlayer player,
            DragonAbilityInstance ability, ExperiencePointsUpgrade.Type type) {
        if (PassiveExperience.usesLevels(ability)) recipient.giveExperienceLevels(amount);
        else recipient.giveExperiencePoints(amount);
    }
}
