package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** C2S：配置面板里的开关动作。 */
record ConfigAction(String action) implements CustomPacketPayload {
    static final Type<ConfigAction> TYPE = new Type<>(ResourceLocation.parse("malzeno:config_action"));
    static final StreamCodec<RegistryFriendlyByteBuf, ConfigAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(24), ConfigAction::action, ConfigAction::new);

    @Override
    public Type<ConfigAction> type() { return TYPE; }

    static void send(String action) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new ConfigAction(action));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (packet, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            switch (packet.action()) {
                case "reverse" -> Options.toggleReverse(player);
                case "impactflash" -> Options.toggleImpactFlash(player);
                default -> { }
            }
        }));
    }
}
