package demo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.extensions.common.*;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public final class BellInput {
    public static boolean reversed() {
        Minecraft mc=Minecraft.getInstance();
        return mc.screen==null && mc.player!=null && mc.player.isAlive()
            && !mc.player.isSpectator() && mc.player.hasEffect(Assets.DIZZY);
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void move(MovementInputUpdateEvent event) {
        if(event.getEntity()!=Minecraft.getInstance().player || !reversed())return;
        var in=event.getInput();
        in.leftImpulse=-in.leftImpulse;
        in.forwardImpulse=-in.forwardImpulse;
        boolean up=in.up, left=in.left;
        in.up=in.down; in.down=up;
        in.left=in.right; in.right=left;
    }

    @EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Icon {
        @SubscribeEvent public static void register(RegisterClientExtensionsEvent event) {
            event.registerMobEffect(new IClientMobEffectExtensions(){
                @Override public boolean renderInventoryIcon(MobEffectInstance effect, EffectRenderingInventoryScreen<?> screen,
                        GuiGraphics g,int x,int y,int z) {
                    g.renderItem(Items.BELL.getDefaultInstance(),x+7,y+8);
                    return true;
                }
                @Override public boolean renderGuiIcon(MobEffectInstance effect, Gui gui, GuiGraphics g,int x,int y,float z,float alpha) {
                    g.renderItem(Items.BELL.getDefaultInstance(),x+4,y+4);
                    return true;
                }
            },Assets.DIZZY);
        }
    }
}

