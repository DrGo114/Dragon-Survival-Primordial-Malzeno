package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 本地演出：0=黑白冲击帧 1=压暗 2=解除压暗。只发施术者本人。 */
record ScreenFx(int kind,int ticks,int variant) implements CustomPacketPayload {
    static final Type<ScreenFx> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("malzeno","screen_fx"));
    static final StreamCodec<RegistryFriendlyByteBuf,ScreenFx> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,ScreenFx::kind,
        ByteBufCodecs.VAR_INT,ScreenFx::ticks,
        ByteBufCodecs.VAR_INT,ScreenFx::variant,
        ScreenFx::new);
    public Type<ScreenFx> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->ScreenFxClient.accept(packet)));
    }
}
