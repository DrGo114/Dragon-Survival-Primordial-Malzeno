package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.network.syncing.SyncComplete;
import demo.FormIds;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SyncComplete.class, remap = false)
abstract class BeloongAltarChoice {
    @Inject(method = "handleServer", at = @At("HEAD"), cancellable = true)
    private static void malzeno$validateChoice(SyncComplete packet, IPayloadContext context, CallbackInfo callback) {
        String species = packet.data().getString(DragonStateHandler.DRAGON_SPECIES);
        if (!FormIds.owns(species) && !FormIds.hiddenFromSelection(species)) return;
        if (!(context.player() instanceof ServerPlayer player)) return;
        if ((!FormIds.hiddenFromSelection(species) || FormIds.MAIDEN.equals(species) && FormIds.isMaiden(player))
                && FormIds.body(species).equals(packet.data().getString("dragon_body"))) return;

        callback.cancel();
        context.enqueueWork(() -> SyncComplete.handleDragonSync(player, true));
    }
}
