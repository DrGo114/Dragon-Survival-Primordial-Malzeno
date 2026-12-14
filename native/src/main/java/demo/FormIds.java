package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public final class FormIds {
    public static final String PRIMORDIAL = "malzeno:primordial";
    public static final String MAIDEN = "malzeno:maiden";
    private static final ResourceLocation DRAGON_TEXTURE = ResourceLocation.parse("malzeno:textures/dragon/primordial.png");
    private static final ResourceLocation MAIDEN_TEXTURE = ResourceLocation.parse("malzeno:textures/dragon/maiden.png");

    private FormIds() {}

    public static String species(Player player) {
        if (player == null) return "";
        var state = DragonStateProvider.getData(player);
        return state.isDragon() ? state.speciesId().toString() : "";
    }

    public static boolean owns(String species) {
        return PRIMORDIAL.equals(species) || MAIDEN.equals(species);
    }

    public static boolean owns(Player player) {
        return owns(species(player));
    }

    public static String skinPart(String species) {
        return MAIDEN.equals(species) ? "maiden" : "primordial";
    }

    public static ResourceLocation baseTexture(String species) {
        return MAIDEN.equals(species) ? MAIDEN_TEXTURE : DRAGON_TEXTURE;
    }
}
