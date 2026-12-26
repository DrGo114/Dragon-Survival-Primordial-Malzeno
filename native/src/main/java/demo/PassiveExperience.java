package demo;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import by.dragonsurvivalteam.dragonsurvival.util.ExperienceUtils;

public final class PassiveExperience {
    private PassiveExperience() {}

    public static boolean usesLevels(DragonAbilityInstance ability) {
        var id = ability.location();
        return id.getNamespace().equals("malzeno")
            && (id.getPath().equals("form_and_flow") || id.getPath().equals("heavenly_tyrant") || id.getPath().equals("blood_awakening"));
    }

    public static int previewTotal(int level, float progress) {
        return (int) (ExperienceUtils.getTotalExperience(level)
            + progress * ExperienceUtils.getExperienceForLevelAfter(level));
    }
}
