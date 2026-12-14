package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.commands.arguments.DragonSpeciesArgument;
import demo.FormIds;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = DragonSpeciesArgument.class, remap = false)
abstract class BeloongSpeciesSuggestions {
    @ModifyArg(method = "listSuggestions", index = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/commands/SharedSuggestionProvider;suggest(Ljava/lang/Iterable;Lcom/mojang/brigadier/suggestion/SuggestionsBuilder;)Ljava/util/concurrent/CompletableFuture;"))
    private Iterable<String> malzeno$filterSuggestions(Iterable<String> candidates) {
        var visible = new ArrayList<String>();
        candidates.forEach(id -> {
            if (!FormIds.hiddenFromSelection(id)) visible.add(id);
        });
        return visible;
    }
}
