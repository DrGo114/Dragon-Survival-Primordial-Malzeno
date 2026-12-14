package demo;

import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.GatherEffectScreenTooltipsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = "malzeno", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class FinanceIcons {
    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        for (var role : Finance.Role.values()) {
            event.registerMobEffect(new ItemIcon(role == Finance.Role.CAPITAL
                ? FinanceIcons::capitalItem : effect -> role.item), role.effect);
        }
        for (var combo : Finance.Combination.values()) {
            event.registerMobEffect(new ItemIcon(combo == Finance.Combination.TAKEOVER
                ? effect -> takeoverItem(combo.icon) : effect -> combo.icon), combo.effect);
        }
    }

    private record ItemIcon(Function<MobEffectInstance, Item> item) implements IClientMobEffectExtensions {
        private ItemStack stack(MobEffectInstance effect) {
            return new ItemStack(item.apply(effect));
        }

        @Override
        public boolean renderGuiIcon(MobEffectInstance effect, Gui gui, GuiGraphics graphics,
                int x, int y, float z, float alpha) {
            graphics.setColor(1, 1, 1, alpha);
            graphics.renderFakeItem(stack(effect), x + 4, y + 4);
            graphics.setColor(1, 1, 1, 1);
            return true;
        }

        @Override
        public boolean renderInventoryIcon(MobEffectInstance effect, EffectRenderingInventoryScreen<?> screen,
                GuiGraphics graphics, int x, int y, int blitOffset) {
            graphics.renderFakeItem(stack(effect), x + 1, y + 8);
            return true;
        }

        @Override
        public boolean renderInventoryText(MobEffectInstance effect, EffectRenderingInventoryScreen<?> screen,
                GuiGraphics graphics, int x, int y, int blitOffset) {
            if (!effect.is(Finance.Role.CAPITAL.effect)) return false;
            var minecraft = Minecraft.getInstance();
            graphics.drawString(minecraft.font, capitalName(effect), x + 28, y + 6, 0xFFFFFF);
            float rate = minecraft.level == null ? 20 : minecraft.level.tickRateManager().tickrate();
            graphics.drawString(minecraft.font, net.minecraft.world.effect.MobEffectUtil.formatDuration(effect, 1, rate),
                x + 28, y + 16, 0x7F7F7F);
            return true;
        }
    }

    private static int capitalIndex(MobEffectInstance effect) {
        return Math.clamp(effect.getAmplifier(), 0, Finance.CAPITAL_ICONS.size() - 1);
    }

    private static Item capitalItem(MobEffectInstance effect) {
        return Finance.CAPITAL_ICONS.get(capitalIndex(effect));
    }

    private static Item takeoverItem(Item fallback) {
        var player = Minecraft.getInstance().player;
        var capital = player == null ? null : player.getEffect(Finance.Role.CAPITAL.effect);
        return capital != null && capital.getAmplifier() >= 1 ? capitalItem(capital) : fallback;
    }

    private static Component capitalName(MobEffectInstance effect) {
        return Component.translatable("effect.malzeno.capital_strangulation." + (capitalIndex(effect) + 1));
    }

    @EventBusSubscriber(modid = "malzeno", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Tooltips {
        @SubscribeEvent
        public static void tooltip(GatherEffectScreenTooltipsEvent event) {
            if (event.getEffectInstance().is(Finance.Role.CAPITAL.effect) && !event.getTooltip().isEmpty()) {
                event.getTooltip().set(0, capitalName(event.getEffectInstance()));
            }
        }

    }
}
