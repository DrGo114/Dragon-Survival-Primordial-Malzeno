package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 黑白闪：只发给施法者本人，纯客户端表演。 */
record ImpactFlash(int ticks) implements CustomPacketPayload {
    static final Type<ImpactFlash> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("malzeno","impact_flash"));
    static final StreamCodec<RegistryFriendlyByteBuf,ImpactFlash> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,ImpactFlash::ticks,ImpactFlash::new);
    public Type<ImpactFlash> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->{
            ImpactFlashClient.start(packet.ticks());
        }));
    }
}
