package demo;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public class BranchInput {
    private static boolean ctrlDown;
    private static String serverReady="";
    private static int pressed=-1;

    static void setReady(String skill) { serverReady=skill; }

    private static boolean ranged(ItemStack item) {
        return !item.isEmpty() && (item.getItem() instanceof CrossbowItem || TaczCompat.isGun(item));
    }

    private static String ready(Minecraft mc) {
        if (mc.player==null || !FormIds.PRIMORDIAL.equals(FormIds.species(mc.player))) return "";
        return serverReady.isEmpty() ? Malzeno.casting(mc.player) : serverReady;
    }

    static boolean shieldFire(Minecraft mc) {
        return BranchKeys.shieldFire && "malzeno:shield".equals(ready(mc))
            && (ranged(mc.player.getMainHandItem()) || ranged(mc.player.getOffhandItem()));
    }

    private static int activePair(Minecraft mc) {
        if (mc.screen!=null || !mc.isWindowActive() || mc.player==null || !mc.player.isAlive()
                || mc.player.isSpectator()) return -1;
        return switch (ready(mc)) {
            case "malzeno:blade" -> 0;
            case "malzeno:shield" -> shieldFire(mc) ? -1 : 2;
            default -> -1;
        };
    }

    private static void send(Minecraft mc,String action) {
        mc.player.connection.sendCommand("malzenobranch "+(pressed%2==0?"left ":"right ")+action);
    }

    private static boolean press(Minecraft mc,InputConstants.Key key) {
        if(HiddenInput.direction(mc,key))return true;
        int pair=activePair(mc);
        if (pair<0) return false;
        for (int i=pair;i<pair+2;i++) {
            if (!BranchKeys.key(i).equals(key)) continue;
            if (pressed<0) {
                pressed=i;
                send(mc,"press");
            }
            return true;
        }
        return false;
    }

    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        serverReady=""; ctrlDown=false; pressed=-1;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        boolean down=net.minecraft.client.gui.screens.Screen.hasControlDown();
        if (down && !ctrlDown && mc.player!=null && mc.screen==null)
            mc.player.connection.sendCommand("malzenorelease");
        ctrlDown=down;
        if (pressed<0) return;
        if (mc.player==null) { pressed=-1; return; }
        if (activePair(mc)!=(pressed & ~1)) {
            send(mc,"cancel");
            pressed=-1;
            return;
        }
        var key=BranchKeys.key(pressed);
        long window=mc.getWindow().getWindow();
        boolean held=key.getType()==InputConstants.Type.MOUSE
            ? GLFW.glfwGetMouseButton(window,key.getValue())==GLFW.GLFW_PRESS
            : InputConstants.isKeyDown(window,key.getValue());
        if (!held) {
            send(mc,"stop");
            pressed=-1;
        }
    }

    @SubscribeEvent public static void keyboard(InputEvent.Key event) {
        if (event.getAction()==GLFW.GLFW_PRESS && event.getKey()!=GLFW.GLFW_KEY_UNKNOWN)
            press(Minecraft.getInstance(),InputConstants.getKey(event.getKey(),event.getScanCode()));
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction()==GLFW.GLFW_PRESS
                && press(Minecraft.getInstance(),InputConstants.Type.MOUSE.getOrCreate(event.getButton())))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!(event.isAttack() || event.isUseItem())) return;
        var mc=Minecraft.getInstance();
        int pair=activePair(mc);
        if (pair<0) return;
        var key=event.getKeyMapping().getKey();
        if (key.equals(BranchKeys.key(pair)) || key.equals(BranchKeys.key(pair+1))) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static Component cooldown(int i,Object[] args) {
        var label=BranchKeys.label(i).copy();
        if(args.length==2){
            try{
                int ticks=Integer.parseInt(args[i%2].toString());
                if(ticks>0)return label.append(String.format(java.util.Locale.ROOT," %.1fs",ticks/20f)).withStyle(net.minecraft.ChatFormatting.GRAY);
                return label.withStyle(net.minecraft.ChatFormatting.AQUA);
            }catch(NumberFormatException ignored){}
        }
        return label;
    }

    @SubscribeEvent public static void hint(ClientChatReceivedEvent.System event) {
        if (!event.isOverlay() || !(event.getMessage().getContents() instanceof TranslatableContents text)) return;
        int pair=switch(text.getKey()) {
            case "malzeno.ui.blade" -> 0;
            case "malzeno.ui.shield" -> 2;
            default -> -1;
        };
        if (pair<0) return;
        if (pair==2 && shieldFire(Minecraft.getInstance())) {
            event.setMessage(Component.translatable("malzeno.panel.firing"));
        } else {
            event.setMessage(Component.empty().append(cooldown(pair,text.getArgs())).append(" | ")
                .append(cooldown(pair+1,text.getArgs())).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
