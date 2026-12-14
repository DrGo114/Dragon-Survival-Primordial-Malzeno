package demo.mixin;

import demo.MaidenPassives;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class MaidenVillagerDiscount {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void malzeno$applyDisguiseDiscount(Player player, CallbackInfo callback) {
        if (!(player instanceof ServerPlayer) || !MaidenPassives.disguised(player)) return;
        // Vanilla recalculates reputation first and resets the special price when trading ends.
        for (var offer : ((Villager) (Object) this).getOffers()) {
            var base = offer.getBaseCostA();
            int cost = offer.getCostA().getCount();
            if (cost <= 1) continue;
            int discounted = Math.max(1, cost * 3 / 4);
            int demand = Math.max(0, Mth.floor(base.getCount() * offer.getDemand() * offer.getPriceMultiplier()));
            int beforeCap = base.getCount() + demand + offer.getSpecialPriceDiff();
            offer.addToSpecialPriceDiff(discounted - beforeCap);
        }
    }
}
