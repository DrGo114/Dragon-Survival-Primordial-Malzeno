package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** S2C：只有服务端确认进入踩头时，客户端才允许执行快速下落。 */
record HiddenState(boolean stomp) implements CustomPacketPayload {
    static final Type<HiddenState> TYPE = new Type<>(ResourceLocation.parse("malzeno:hidden_state"));
    static final StreamCodec<RegistryFriendlyByteBuf, HiddenState> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HiddenState::stomp, HiddenState::new);

    @Override
    public Type<HiddenState> type() { return TYPE; }

    static void send(ServerPlayer p, boolean stomp) {
        PacketDistributor.sendToPlayer(p, new HiddenState(stomp));
    }

    static void register(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> ctx.enqueueWork(() -> HiddenLocal.stomp = packet.stomp()));
    }
}
