package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbility;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import demo.FormIds;
import demo.BeloongUtilityAbilities;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MagicData.class, remap = false)
abstract class BeloongAbilityIsolation {
    @Inject(method = "addAbility", at = @At("HEAD"), cancellable = true)
    private void malzeno$restrictLearning(ServerPlayer player, Holder<DragonAbility> ability,
            CallbackInfoReturnable<Boolean> result) {
        if (!malzeno$permitted(player, ability)) {
            result.setReturnValue(BeloongUtilityAbilities.deferQuestAbility(player, ability));
        }
    }

    @Inject(method = "checkCast", at = @At("HEAD"), cancellable = true)
    private void malzeno$restrictCasting(Player player, DragonAbilityInstance ability,
            CallbackInfoReturnable<Boolean> result) {
        var holder = player.registryAccess().registryOrThrow(DragonAbility.REGISTRY).getHolder(ability.key());
        if (holder.isPresent() && !malzeno$permitted(player, holder.get())) result.setReturnValue(false);
    }

    @Unique
    private static boolean malzeno$permitted(Player player, Holder<DragonAbility> ability) {
        boolean owned = ability.unwrapKey().map(key -> key.location().getNamespace().equals("malzeno")).orElse(false);
        if (!FormIds.owns(player)) return !owned;
        if (BeloongUtilityAbilities.isQuestAbility(player, ability)) return true;
        return (owned || BeloongUtilityAbilities.isNativeUtility(player, ability))
            && DragonStateProvider.getData(player).species().value().abilities().contains(ability);
    }
}
