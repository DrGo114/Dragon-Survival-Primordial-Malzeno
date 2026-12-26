package demo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record BranchReady(String skill) implements CustomPacketPayload {
    static final Type<BranchReady> TYPE=new Type<>(ResourceLocation.parse("malzeno:branch_ready"));
    static final StreamCodec<RegistryFriendlyByteBuf,BranchReady> CODEC=StreamCodec.composite(
        ByteBufCodecs.stringUtf8(32),BranchReady::skill,BranchReady::new);

    public Type<BranchReady> type(){return TYPE;}

    static boolean supports(String key){return key.equals("malzeno:blade")||key.equals("malzeno:shield");}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->
            ctx.enqueueWork(()->BranchInput.setReady(packet.skill())));
    }

    static void sync(ServerPlayer player,Malzeno.State state){
        String key=Malzeno.casting(player);
        if(!supports(key)||(!state.action.isEmpty()&&!Zanshin.learned(player))||player.level().getGameTime()<state.available.getOrDefault(key,0L))key="";
        if(key.equals(state.sentReady))return;
        state.sentReady=key;
        PacketDistributor.sendToPlayer(player,new BranchReady(key));
    }
}
