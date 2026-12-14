package demo;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.GatherEffectScreenTooltipsEvent;

/** 在效果界面补充金融状态的说明文本。 */
@EventBusSubscriber(modid="malzeno", value=Dist.CLIENT)
public final class FinanceTooltip {
    @SubscribeEvent
    static void gather(GatherEffectScreenTooltipsEvent event) {
        var id = event.getEffectInstance().getEffect().unwrapKey().map(key -> key.location()).orElse(null);
        if (id == null || !"malzeno".equals(id.getNamespace())) return;
        if (!Finance.isFinanceEffect(id.getPath())) return;
        event.getTooltip().add(Component.translatable("effect.malzeno." + id.getPath() + ".description")
            .withStyle(ChatFormatting.GRAY));
    }
}
