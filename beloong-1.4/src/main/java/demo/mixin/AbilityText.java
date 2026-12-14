package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.render.AbilityAndPenaltyTooltipRenderer;
import by.dragonsurvivalteam.dragonsurvival.registry.datagen.Translation;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbility;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import demo.LocalizedTooltips;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AbilityAndPenaltyTooltipRenderer.class, remap = false)
abstract class AbilityText {
    @Redirect(method = "drawAbilityTooltip", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent malzeno$description(String key) {
        return LocalizedTooltips.component(key);
    }

    @Redirect(method = "drawAbilityTooltip", at = @At(value = "INVOKE",
        target = "Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbility;getInfo(Lnet/minecraft/world/entity/player/Player;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;)Ljava/util/List;"))
    private static List<Component> malzeno$details(DragonAbility ability, Player player, DragonAbilityInstance instance) {
        var info = ability.getInfo(player, instance);
        if (!instance.location().getNamespace().equals("malzeno")) return info;
        String key = Translation.Type.ABILITY_DESCRIPTION.wrap(instance.location()) + "_shift";
        if (!I18n.exists(key)) return info;

        var details = new ArrayList<Component>(info.size() + 2);
        if (key.equals("dragon_ability.malzeno.blood_awakening.desc_shift")) {
            details.addAll(info);
            if (!info.isEmpty()) details.add(Component.empty());
            details.add(LocalizedTooltips.component(key));
            return details;
        }
        details.add(LocalizedTooltips.component(key));
        if (!info.isEmpty()) details.add(Component.empty());
        details.addAll(info);
        return details;
    }
}
