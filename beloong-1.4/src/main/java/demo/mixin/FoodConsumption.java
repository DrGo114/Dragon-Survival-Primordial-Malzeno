package demo.mixin;

import demo.FormIds;
import demo.SpeciesRules;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemStack.class)
abstract class FoodConsumption {
    // Suspicious stew and some mod foods add effects manually outside FoodProperties.
    @Redirect(method = "finishUsingItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/Item;finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack malzeno$finishFood(Item item, ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof Player player && FormIds.owns(player) && stack.getFoodProperties(player) != null) {
            return SpeciesRules.finishFood(item, stack, level, player);
        }
        return item.finishUsingItem(stack, level, user);
    }
}
