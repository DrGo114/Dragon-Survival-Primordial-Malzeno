package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import demo.EmoteMusic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value=DragonEntity.class,remap=false)
abstract class MusicalEmoteStop {
    // SyncEmote decodes a fresh record, but DragonEntity.stopEmote compares by identity.
    @ModifyVariable(method="stopEmote(Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/body/emotes/DragonEmote;)V",
            at=@At("HEAD"),argsOnly=true,ordinal=0)
    private DragonEmote malzeno$resolveMusic(DragonEmote incoming) {
        if(incoming!=null && EmoteMusic.musical(incoming.animationKey())) {
            for(var e:((DragonEntity)(Object)this).getCurrentlyPlayingEmotes())
                if(e!=null && incoming.animationKey().equals(e.animationKey())) return e;
        }
        return incoming;
    }
}
