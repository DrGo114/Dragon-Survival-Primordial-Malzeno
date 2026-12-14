package demo;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The two hooks have mirrored layouts. Keep vanilla shaped recipe data and book placement. */
final class HookRecipe extends ShapedRecipe {
    private static final RecipeSerializer<HookRecipe> SERIALIZER = new RecipeSerializer<>() {
        private final MapCodec<HookRecipe> json = SHAPED_RECIPE.codec().xmap(HookRecipe::new, r -> r);
        private final StreamCodec<RegistryFriendlyByteBuf, HookRecipe> network =
            SHAPED_RECIPE.streamCodec().map(HookRecipe::new, r -> r);

        @Override public MapCodec<HookRecipe> codec() { return json; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, HookRecipe> streamCodec() { return network; }
    };

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> types = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "malzeno");
        types.register("hook_shaped", () -> SERIALIZER);
        types.register(bus);
    }

    private HookRecipe(ShapedRecipe source) {
        // The vanilla shaped serializer supplies a fixed result, independent of registry lookups.
        super(source.getGroup(), source.category(), source.pattern, source.getResultItem(null), source.showNotification());
    }

    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER; }

    @Override public boolean matches(CraftingInput input, Level level) {
        if (input.width() != getWidth() || input.height() != getHeight()) return false;
        var slots = getIngredients();
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).test(input.getItem(i))) return false;
        }
        return true;
    }
}
