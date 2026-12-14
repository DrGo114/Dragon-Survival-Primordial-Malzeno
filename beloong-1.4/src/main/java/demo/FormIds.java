package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public final class FormIds {
    public static final String PRIMORDIAL = "malzeno:primordial_cb";
    public static final String MAIDEN = "malzeno:maiden_cb";
    public static final String DRAGON_BODY = "malzeno:primordial_cb_body";
    public static final String MAIDEN_BODY = "malzeno:maiden_cb_body";
    public static final String MAIDEN_STAGE = "malzeno:maiden";
    public static final double DRAGON_MIN_GROWTH = 10.0;
    public static final double DRAGON_MAX_GROWTH = 300.0;
    public static final double MAIDEN_MIN_GROWTH = 40.0;
    public static final double MAIDEN_MAX_GROWTH = DRAGON_MAX_GROWTH;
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

    public static boolean owns(ResourceLocation species) {
        return species != null && owns(species.toString());
    }

    public static boolean owns(Player player) {
        return owns(species(player));
    }

    public static boolean isMaiden(Player player) {
        return MAIDEN.equals(species(player));
    }

    public static boolean hiddenFromSelection(String species) {
        return MAIDEN.equals(species) || "malzeno:primordial".equals(species) || "malzeno:maiden".equals(species);
    }

    public static String body(String species) {
        return switch (species) {
            case PRIMORDIAL -> DRAGON_BODY;
            case MAIDEN -> MAIDEN_BODY;
            default -> species;
        };
    }

    public static String skinPart(String species) {
        return MAIDEN.equals(species) ? "maiden" : "primordial";
    }

    public static ResourceLocation baseTexture(String species) {
        return MAIDEN.equals(species) ? MAIDEN_TEXTURE : DRAGON_TEXTURE;
    }

    public static String stage(String species, double growth) {
        if (MAIDEN.equals(species)) return MAIDEN_STAGE;
        if (growth < 50) return "malzeno:newborn";
        if (growth < 100) return "malzeno:young";
        if (growth < 150) return "malzeno:adult";
        if (growth < 200) return "malzeno:ancient";
        if (growth < 250) return "malzeno:archean";
        return "malzeno:progenitor";
    }
}
