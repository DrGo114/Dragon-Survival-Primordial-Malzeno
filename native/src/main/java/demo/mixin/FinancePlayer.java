package demo.mixin;

import demo.Finance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public class FinancePlayer {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemCooldowns;tick()V"))
    private void mzPauseItemCooldowns(ItemCooldowns cooldowns) {
        if (!Finance.frozen((Player) (Object) this)) cooldowns.tick();
    }

    @Redirect(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V"))
    private void mzReduceFoodRecovery(FoodData food, FoodProperties properties) {
        if (!Finance.inflation((Player) (Object) this)) {
            food.eat(properties);
            return;
        }
        food.setFoodLevel(Math.min(20, food.getFoodLevel() + Math.round(properties.nutrition() * .25f)));
        food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + properties.saturation() * .25f));
    }
}
