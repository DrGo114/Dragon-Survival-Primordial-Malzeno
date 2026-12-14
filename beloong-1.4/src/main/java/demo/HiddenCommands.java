package demo;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** 独立注册隐藏招式调试命令，避免和 Malzeno.commands 的其他命令注册互相影响。 */
@EventBusSubscriber(modid = "malzeno")
public final class HiddenCommands {
    private HiddenCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("mzultimate")
                .requires(src -> src.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && FormIds.owns(p))
                .then(Commands.literal("rise").executes(c -> {
                    HiddenUltimate.rise(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("chord").executes(c -> {
                    HiddenUltimate.chord(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("airjump").executes(c -> {
                    HiddenUltimate.airJump(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("drill").executes(c -> {
                    HiddenUltimate.drill(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("reset").executes(c -> {
                    HiddenUltimate.reset(c.getSource().getPlayerOrException());
                    return 1;
                })));
        if(Diag.enabled()) Diag.log("[MZHIDDEN] registered /mzultimate");
    }
}
