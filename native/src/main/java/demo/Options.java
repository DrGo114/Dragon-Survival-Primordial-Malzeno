package demo;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
final class Options {
    static int level(net.minecraft.world.entity.player.Player p,String ability){
        for(var entry:MagicData.getData(p).getAbilities().entrySet())
            if(entry.getKey().location().getNamespace().equals("malzeno")&&entry.getKey().location().getPath().equals(ability))
                return entry.getValue().isDisabled(false)?0:entry.getValue().level();
        return 0;
    }
    private static MutableComponent link(String label,String command){
        return Component.translatable(label).withStyle(style->style.withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command)));
    }
    static void toggleReverse(ServerPlayer p){
        var d=p.getPersistentData();
        d.putBoolean("mz_reverse",!d.getBoolean("mz_reverse"));
    }

    static void toggleImpactFlash(ServerPlayer p){
        p.getPersistentData().putBoolean("mz_impactflash",!impactFlash(p));
    }

    static void menu(ServerPlayer p){
        p.sendSystemMessage(Component.translatable("malzeno.panel.balance",Malzeno.bal(p)).append("   ").append(link(p.getPersistentData().getBoolean("mz_reverse")?"malzeno.panel.increase":"malzeno.panel.decrease","/malzeno reverse"))
            .append("   ").append(link(impactFlash(p)?"malzeno.ui.flash_on":"malzeno.ui.flash_off","/malzeno impactflash")));
    }
    static void register(RegisterCommandsEvent e){
        var cmd=Commands.literal("malzeno").requires(src->src.getEntity() instanceof ServerPlayer p&&Malzeno.species(p).startsWith("malzeno:"));
        cmd.then(Commands.literal("status").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var s=Malzeno.state(p);ctx.getSource().sendSuccess(()->Component.literal(Malzeno.species(p)+" / "+Malzeno.form(p)+" / "+s.action+" / balance "+Malzeno.bal(p)),false);return 1;}));
        cmd.then(Commands.literal("reverse").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var d=p.getPersistentData();d.putBoolean("mz_reverse",!d.getBoolean("mz_reverse"));menu(p);return 1;}));
        cmd.then(Commands.literal("impactflash").executes(ctx->{var p=ctx.getSource().getPlayerOrException();p.getPersistentData().putBoolean("mz_impactflash",!impactFlash(p));menu(p);return 1;}));
        e.getDispatcher().register(cmd);
    }
    static boolean impactFlash(ServerPlayer p){
        var d=p.getPersistentData();
        return !d.contains("mz_impactflash")||d.getBoolean("mz_impactflash");
    }
}
