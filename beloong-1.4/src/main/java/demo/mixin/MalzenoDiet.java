package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonFoodHandler;
import by.dragonsurvivalteam.dragonsurvival.registry.data_maps.DietEntryCache;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import demo.FormIds;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonFoodHandler.class, remap = false)
abstract class MalzenoDiet {
    @Inject(method = "getDragonFoodProperties", at = @At("HEAD"), cancellable = true)
    private static void malzeno$omnivore(Holder<DragonSpecies> species, ItemStack stack, FoodProperties original,
                                         CallbackInfoReturnable<FoodProperties> result) {
        var key = species == null ? null : species.getKey();
        if (key == null || !FormIds.owns(key.location().toString())) return;

        // DS also queries this method with null to look up a custom eating duration.
        // For regular foods keep the item's own duration, nutrition, and container.
        FoodProperties food = original;
        if (food == null && !stack.has(DataComponents.FOOD) && !DragonFoodHandler.dragonFoodHandlingIsDisabled()) {
            food = DietEntryCache.getDiet(species, stack.getItem());
        }
        if (food != null && !food.effects().isEmpty()) {
            food = new FoodProperties(food.nutrition(), food.saturation(), food.canAlwaysEat(),
                food.eatSeconds(), food.usingConvertsTo(), List.of());
        }
        result.setReturnValue(food);
    }
}
