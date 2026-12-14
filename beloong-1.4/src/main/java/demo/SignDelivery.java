package demo;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class SignDelivery {
    private static final String ESCROW="mz_sign_delivery";
    record Edit(String nonce,List<String> lines) implements CustomPacketPayload {
        static final Type<Edit> TYPE=new Type<>(ResourceLocation.parse("malzeno:sign_edit"));
        static final StreamCodec<RegistryFriendlyByteBuf,Edit> CODEC=StreamCodec.composite(ByteBufCodecs.stringUtf8(36),Edit::nonce,ByteBufCodecs.stringUtf8(90).apply(ByteBufCodecs.list(4)),Edit::lines,Edit::new);
        public Type<Edit> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playBidirectional(Edit.TYPE,Edit.CODEC,(edit,ctx)->ctx.enqueueWork(()->{
            if(ctx.player() instanceof ServerPlayer p)finish(p,edit);
            else LocalSign.show(edit);
        }));
    }
    static void open(ServerPlayer p,ItemStack item){
        if(p.getPersistentData().contains(ESCROW)){p.spawnAtLocation(item);return;}
        var escrow=new CompoundTag();String nonce=UUID.randomUUID().toString();
        escrow.putString("nonce",nonce);escrow.putLong("expiry",p.level().getGameTime()+600);escrow.put("item",item.save(p.registryAccess()));
        p.getPersistentData().put(ESCROW,escrow);
        List<String> lines=new ArrayList<>();var nbt=item.getOrDefault(DataComponents.BLOCK_ENTITY_DATA,CustomData.EMPTY).copyTag();
        var old=nbt.getCompound("front_text").getList("messages",Tag.TAG_STRING);
        for(int i=0;i<4;i++){String line="";if(i<old.size())try{var c=net.minecraft.network.chat.Component.Serializer.fromJson(old.getString(i),p.registryAccess());if(c!=null)line=c.getString();}catch(RuntimeException ignored){}lines.add(line.substring(0,Math.min(90,line.length())));}
        PacketDistributor.sendToPlayer(p,new Edit(nonce,lines));
    }
    static void finish(ServerPlayer p,Edit request){
        var escrow=p.getPersistentData().getCompound(ESCROW);if(!p.getPersistentData().contains(ESCROW)||p.level().getGameTime()>=escrow.getLong("expiry")||!escrow.getString("nonce").equals(request.nonce())||request.lines().size()!=4||escrow.getBoolean("filtering"))return;
        escrow.putBoolean("filtering",true);
        p.getTextFilter().processMessageBundle(request.lines()).thenAcceptAsync(result->{
            if(!p.isAlive()||p.hasDisconnected()||!request.nonce().equals(p.getPersistentData().getCompound(ESCROW).getString("nonce")))return;
            ItemStack item=take(p);if(item.isEmpty())return;
            var modifications=item.getOrDefault(DataComponents.BLOCK_ENTITY_DATA,CustomData.EMPTY).copyTag();
            modifications.putString("id",BuiltInRegistries.ITEM.getKey(item.getItem()).getPath().contains("hanging")?"minecraft:hanging_sign":"minecraft:sign");
            var front=modifications.getCompound("front_text");var lines=new ListTag();
            for(var text:result)lines.add(StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal(text.filteredOrEmpty()),p.registryAccess())));
            front.put("messages",lines);front.remove("filtered_messages");modifications.put("front_text",front);item.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(modifications));give(p,item);
        },p.server);
    }
    static ItemStack take(ServerPlayer p){
        var data=p.getPersistentData();var record=data.getCompound(ESCROW);data.remove(ESCROW);
        return ItemStack.parseOptional(p.registryAccess(),record.getCompound("item"));
    }
    static void give(ServerPlayer p,ItemStack item){if(!item.isEmpty()&&!p.addItem(item))p.drop(item,false);}
    static void cleanup(ServerPlayer p,boolean force){
        var data=p.getPersistentData();if(data.contains(ESCROW)&&(force||p.level().getGameTime()>=data.getCompound(ESCROW).getLong("expiry")))give(p,take(p));
    }
}
