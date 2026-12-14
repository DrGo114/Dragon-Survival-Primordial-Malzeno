package demo.mixin;
import demo.FormIds;

import by.dragonsurvivalteam.dragonsurvival.client.handlers.ClientFlightHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 原初爵银龙持白银翼刃时，走原生稳定悬停分支。 */
@Mixin(value=ClientFlightHandler.class, remap=false)
public abstract class SilverWingHover {
    @Redirect(method="lambda$flightControl$2",
        at=@At(value="FIELD", target="Lby/dragonsurvivalteam/dragonsurvival/server/handlers/ServerFlightHandler;stableHover:Z"),
        remap=false)
    private static boolean mzStableHover(){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p!=null){
            try{
                if(DragonStateProvider.getData(p).speciesId().toString().equals(FormIds.PRIMORDIAL)) return true;
            }catch(Throwable ignored){}
        }
        return by.dragonsurvivalteam.dragonsurvival.server.handlers.ServerFlightHandler.stableHover;
    }
}
