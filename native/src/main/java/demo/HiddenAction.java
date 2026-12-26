package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 隐藏招式输入走专用包，不依赖服务端命令树。 */
record HiddenAction(String action) implements CustomPacketPayload {
    static final Type<HiddenAction> TYPE = new Type<>(ResourceLocation.parse("malzeno:hidden_action"));
    static final StreamCodec<RegistryFriendlyByteBuf, HiddenAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(24), HiddenAction::action, HiddenAction::new);

    @Override
    public Type<HiddenAction> type() {
        return TYPE;
    }

    static void send(String action) {
        PacketDistributor.sendToServer(new HiddenAction(action));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (packet, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || !player.isAlive()
                    || player.isSpectator() || !FormIds.owns(player)) return;
            if(Diag.enabled()) Diag.log("[MZHIDDEN] packet " + packet.action() + " species=" + FormIds.species(player));
            switch (packet.action()) {
                case "tide" -> HiddenUltimate.superCast(player,true);
                case "misogi" -> HiddenUltimate.superCast(player,false);
                case "jump" -> HiddenUltimate.jump(player);
                case "rise" -> HiddenUltimate.rise(player);
                case "chord" -> HiddenUltimate.chord(player);
                case "airjump" -> HiddenUltimate.airJump(player);
                case "drill" -> HiddenUltimate.drill(player);
                case "reset" -> HiddenUltimate.reset(player);
                default -> { }
            }
        }));
    }
}
