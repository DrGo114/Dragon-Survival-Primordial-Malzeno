package demo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
final class LocalSign {
    static void show(SignDelivery.Edit edit){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        var sign=new SignBlockEntity(mc.player.blockPosition(),Blocks.OAK_SIGN.defaultBlockState());sign.setLevel(mc.level);
        for(int i=0;i<edit.lines().size();i++)sign.setText(sign.getText(true).setMessage(i,Component.literal(edit.lines().get(i))),true);
        mc.setScreen(new SignEditScreen(sign,true,false){
            @Override public boolean isPauseScreen(){return false;}
            @Override public void tick(){}
            @Override public void removed(){if(mc.getConnection()!=null){List<String> lines=new ArrayList<>();for(int i=0;i<4;i++)lines.add(sign.getText(true).getMessage(i,false).getString());PacketDistributor.sendToServer(new SignDelivery.Edit(edit.nonce(),lines));}}
        });
    }
}
