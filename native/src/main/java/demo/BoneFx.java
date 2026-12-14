package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.concurrent.ConcurrentLinkedQueue;

/** 服务端说“在哪根骨骼上、用什么贴图、转多少度播特效”，客户端自己取骨骼坐标与朝向。 */
record BoneFx(int entity,String tex,String bone,float roll) implements CustomPacketPayload {
    static final Type<BoneFx> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("malzeno","bonefx"));
    static final StreamCodec<RegistryFriendlyByteBuf,BoneFx> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,BoneFx::entity, ByteBufCodecs.STRING_UTF8,BoneFx::tex,
        ByteBufCodecs.STRING_UTF8,BoneFx::bone, ByteBufCodecs.FLOAT,BoneFx::roll,
        BoneFx::new);

    static final ConcurrentLinkedQueue<Pending> pending=new ConcurrentLinkedQueue<>();
    record Pending(int entity,String tex,String bone,float roll,int tries){}

    public Type<BoneFx> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->
            pending.add(new Pending(packet.entity,packet.tex,packet.bone,packet.roll,0))));
    }

    /** 服务端：发给能看到这个玩家的所有客户端（含自己）。 */
    static void send(net.minecraft.server.level.ServerPlayer p,String tex,String bone,float roll){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
            new BoneFx(p.getId(),tex,bone,roll));
    }
}
