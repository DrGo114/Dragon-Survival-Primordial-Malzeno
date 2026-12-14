package demo;

import by.dragonsurvivalteam.dragonsurvival.registry.DSItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CreativeTabs {
    public static final CustomModelData CREST_ICON = new CustomModelData(0x4D5A43);
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "malzeno");

    static {
        TABS.register("supplies", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.malzeno.supplies"))
            .icon(() -> {
                var icon = new ItemStack(DSItems.DRAGON_SOUL.value());
                icon.set(DataComponents.CUSTOM_MODEL_DATA, CREST_ICON);
                return icon;
            })
            .displayItems((parameters, output) -> {
                output.accept(Malzeno.INACTIVE_QURIO.get());
                output.accept(Malzeno.BUNNY_DANGO.get());
                output.accept(MaidenArms.MOON.get());
                output.accept(MaidenArms.SUN.get());
                output.accept(MaidenArms.LEFT.get());
                output.accept(MaidenArms.RIGHT.get());
            })
            .build());
    }

    private CreativeTabs() {}

    static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
