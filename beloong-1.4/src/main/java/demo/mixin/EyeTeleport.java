package demo.mixin;
import demo.MaidenEyes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class EyeTeleport {
    @Inject(method="handleTeleportEntity",at=@At("RETURN"))
    private void mzRemoteJump(ClientboundTeleportEntityPacket packet,CallbackInfo ci) {
        var level=Minecraft.getInstance().level;
        if(level!=null && level.getEntity(packet.getId()) instanceof net.minecraft.world.entity.player.Player p)
            MaidenEyes.forget(p);
    }
    @Inject(method="handleMovePlayer",at=@At("RETURN"))
    private void mzLocalJump(ClientboundPlayerPositionPacket packet,CallbackInfo ci) {
        MaidenEyes.forget(Minecraft.getInstance().player);
    }
}
