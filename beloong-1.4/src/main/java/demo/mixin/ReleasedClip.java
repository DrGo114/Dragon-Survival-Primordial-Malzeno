package demo.mixin;
import demo.FormIds;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.ability.animation.*;
import com.mojang.datafixers.util.Pair;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DragonEntity.class,remap=false)
abstract class ReleasedClip {
    @Shadow private Pair<AbilityAnimation,AnimationType> currentAbilityAnimation;
    @Inject(method="setCurrentAbilityAnimation", at=@At("HEAD"), cancellable=true)
    private void finishReleasedClip(Pair<AbilityAnimation,AnimationType> next, CallbackInfo ci) {
        if(next!=null || currentAbilityAnimation==null || currentAbilityAnimation.getSecond()!=AnimationType.PLAY_ONCE) return;
        var player=((DragonEntity)(Object)this).getPlayer();
        if(player==null) return;
        var state=DragonStateProvider.getData(player);
        if(!state.isDragon() || !FormIds.owns(state.speciesId())) return;
        String name=currentAbilityAnimation.getFirst().getName();
        if(name.startsWith("Skill") || name.equals("SpecialSkill_Through")) ci.cancel();
    }
}
