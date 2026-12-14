package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.network.player.SyncDesiredGrowth;
import by.dragonsurvivalteam.dragonsurvival.network.player.SyncGrowth;
import demo.Malzeno;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DragonStateHandler.class, remap = false)
abstract class FormGrowthSync {
    @Redirect(method = {
        "setGrowth(Lnet/minecraft/world/entity/player/Player;DZ)V",
        "setDesiredGrowth(Lnet/minecraft/world/entity/player/Player;D)V"
    }, at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/network/PacketDistributor;sendToPlayersTrackingEntityAndSelf(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"), require = 2)
    private void malzeno$deferGrowthUntilFormSnapshot(Entity entity, CustomPacketPayload payload,
            CustomPacketPayload[] additional) {
        // The command's SyncComplete carries both growth values alongside the new species and body.
        if (additional.length == 0 && (payload instanceof SyncGrowth || payload instanceof SyncDesiredGrowth)
                && Malzeno.defersMaidenGrowthSync(entity)) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload, additional);
    }
}
