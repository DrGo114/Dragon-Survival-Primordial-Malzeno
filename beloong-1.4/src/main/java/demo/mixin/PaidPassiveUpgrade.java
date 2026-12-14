package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.upgrade.ExperiencePointsUpgrade;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ExperiencePointsUpgrade.class, remap = false)
abstract class PaidPassiveUpgrade {
    @Redirect(method = "canModifyLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;hasInfiniteMaterials()Z"))
    private boolean malzeno$allowFreeUpgrade(Player player, Player requester, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type) {
        return !malzeno$isPaidPassive(ability) && player.hasInfiniteMaterials();
    }

    @Redirect(method = "apply(Lnet/minecraft/server/level/ServerPlayer;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/upgrade/ExperiencePointsUpgrade$Type;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;hasInfiniteMaterials()Z"))
    private boolean malzeno$allowFreeSettlement(ServerPlayer player, ServerPlayer requester, DragonAbilityInstance ability,
            ExperiencePointsUpgrade.Type type) {
        return !malzeno$isPaidPassive(ability) && player.hasInfiniteMaterials();
    }

    @Unique
    private static boolean malzeno$isPaidPassive(DragonAbilityInstance ability) {
        var id = ability.location();
        return id.getNamespace().equals("malzeno")
            && (id.getPath().equals("heavenly_tyrant") || id.getPath().equals("blood_awakening"));
    }
}
