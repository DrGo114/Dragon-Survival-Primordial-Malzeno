package demo;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.client.event.InputEvent;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public class BranchInput {
 private static boolean ctrlDown;
 private static String serverReady="";
 private static String pressedSide="";
 static void setReady(String skill){serverReady=skill;}
 @SubscribeEvent public static void disconnect(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){serverReady="";ctrlDown=false;pressedSide="";}
 @SubscribeEvent public static void onTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();
  boolean down=net.minecraft.client.gui.screens.Screen.hasControlDown();
  if(down&&!ctrlDown&&mc.player!=null&&mc.screen==null)mc.player.connection.sendCommand("malzenorelease");
  ctrlDown=down;
  if(!pressedSide.isEmpty()){
   if(mc.player==null){pressedSide="";return;}
   String ready=serverReady.isEmpty()?Malzeno.casting(mc.player):serverReady;
   boolean branchReady=BranchReady.supports(ready);
   boolean held=pressedSide.equals("left")?mc.options.keyAttack.isDown():mc.options.keyUse.isDown();
   if(!branchReady||!held){
    if(branchReady)mc.player.connection.sendCommand("malzenobranch "+pressedSide+" stop");
    pressedSide="";
   }
  }
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST)
 public static void onClick(InputEvent.InteractionKeyMappingTriggered event){
  var mc=Minecraft.getInstance();if(mc.screen!=null||mc.player==null||!(event.isAttack()||event.isUseItem()))return;
  String ready=serverReady.isEmpty()?Malzeno.casting(mc.player):serverReady;
  if(!BranchReady.supports(ready))return;
  event.setSwingHand(false);event.setCanceled(true);
  if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND){
   String side=event.isAttack()?"left":"right";
   mc.player.connection.sendCommand("malzenobranch "+side+" press");
   pressedSide=side;
  }
 }
}
