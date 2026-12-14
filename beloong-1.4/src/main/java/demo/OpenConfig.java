package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** S2C：带当前状态打开客户端配置面板。 */
record OpenConfig(int balance, boolean reverse, boolean impactFlash) implements CustomPacketPayload {
    static final Type<OpenConfig> TYPE = new Type<>(ResourceLocation.parse("malzeno:open_config"));
    static final StreamCodec<RegistryFriendlyByteBuf, OpenConfig> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenConfig::balance,
            ByteBufCodecs.BOOL, OpenConfig::reverse,
            ByteBufCodecs.BOOL, OpenConfig::impactFlash,
            OpenConfig::new);

    @Override
    public Type<OpenConfig> type() { return TYPE; }

    static void send(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new OpenConfig(
                Malzeno.bal(p),
                p.getPersistentData().getBoolean("mz_reverse"),
                Options.impactFlash(p)));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, ctx) -> ctx.enqueueWork(() -> OpenConfigClient.open(packet)));
    }
}
