package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 龙脉 / 平衡值 / 形态 / 强化状态：只发给本人，给 HUD 用。 */
record VeinSync(int vein,int balance,String form,boolean empowered) implements CustomPacketPayload {
    static final Type<VeinSync> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("malzeno","vein_sync"));
    static final StreamCodec<RegistryFriendlyByteBuf,VeinSync> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,VeinSync::vein,
        ByteBufCodecs.VAR_INT,VeinSync::balance,
        ByteBufCodecs.STRING_UTF8,VeinSync::form,
        ByteBufCodecs.BOOL,VeinSync::empowered,
        VeinSync::new);
    public Type<VeinSync> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->VeinClient.accept(packet)));
    }
}
