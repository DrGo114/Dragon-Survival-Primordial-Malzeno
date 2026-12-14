package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.codecs.UnlockableBehavior.SpeciesEntry;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import demo.FormIds;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonSpecies.class, remap = false)
abstract class BeloongSpeciesSelection {
    @Inject(method = "getSpecies", at = @At("RETURN"))
    private static void malzeno$filterSpecies(ServerPlayer player, boolean includeLocked,
            CallbackInfoReturnable<List<SpeciesEntry>> result) {
        result.getReturnValue().removeIf(entry -> entry.species().unwrapKey()
            .map(key -> FormIds.hiddenFromSelection(key.location().toString())).orElse(false));
    }
}
