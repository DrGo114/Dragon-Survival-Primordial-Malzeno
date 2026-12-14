package demo.mixin;

import demo.SonicSpinDamage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 旋冲命中时标记本次直接攻击，供伤害事件放大 25%。 */
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.server.handlers.ServerFlightHandler", remap=false)
public abstract class SonicSpinMixin {
    @Redirect(method="playerFlightAttacks",
        at=@At(value="INVOKE", target="Lnet/minecraft/world/entity/player/Player;attack(Lnet/minecraft/world/entity/Entity;)V"),
        remap=false)
    private static void mzSpinAttack(Player player, Entity target){
        if(!SonicSpinDamage.isPrimordial(player)){player.attack(target);return;}
        SonicSpinDamage.begin(player,target);
        try{player.attack(target);}finally{SonicSpinDamage.end();}
    }
}
