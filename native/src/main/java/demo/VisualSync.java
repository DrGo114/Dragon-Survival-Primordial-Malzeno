package demo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.concurrent.ConcurrentHashMap;

record VisualSync(int entity,String clip,long tick,int balance) implements CustomPacketPayload {
    static final Type<VisualSync> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("malzeno","visual"));
    static final StreamCodec<RegistryFriendlyByteBuf,VisualSync> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,VisualSync::entity, ByteBufCodecs.STRING_UTF8,VisualSync::clip,
        ByteBufCodecs.VAR_LONG,VisualSync::tick, ByteBufCodecs.VAR_INT,VisualSync::balance, VisualSync::new);
    static final java.util.Map<Integer,VisualSync> running=new ConcurrentHashMap<>();
    static int meter;
    public Type<VisualSync> type(){return TYPE;}
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->{
            if(packet.clip.startsWith("@flow/")){ FlowHud.receive(packet); return; }
            if(packet.clip.startsWith("@eye/")){ EyeState.receive(ctx.player(),packet.entity,packet.clip.substring(5)); return; }
            if(ctx.player().getId()==packet.entity){
                if(packet.clip.startsWith("SP_Skill_"))
                    HiddenLocal.superUntil=ctx.player().tickCount+(packet.clip.endsWith("_flow")?24:30);
                meter=packet.balance;
                if(packet.clip.equals("skill0_2KK")||packet.clip.equals("skill0_2KK_flow"))
                    HiddenLocal.fast=packet.clip.endsWith("_flow");
            }
            if(!packet.clip.isEmpty()){
                running.entrySet().removeIf(e->e.getValue().tick<packet.tick-100||e.getValue().tick>packet.tick);
                running.put(packet.entity,packet);
                if(Diag.enabled()) Diag.log("[MZCLIP] start clip="+packet.clip+" id="+packet.entity);
            }
        }));
    }
}
