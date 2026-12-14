package demo.mixin;

import demo.Finance;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemStack.class)
public class FinanceWear {
    @Redirect(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;damageItem(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)I"))
    private int mzIncreaseWear(Item item, ItemStack stack, int amount, LivingEntity holder, Consumer<Item> onBreak) {
        if (amount > 0 && Finance.depreciated(holder)) {
            amount += amount / 2 + (amount % 2 == 1 && holder.getRandom().nextBoolean() ? 1 : 0);
        }
        return item.damageItem(stack, amount, holder, onBreak);
    }
}
