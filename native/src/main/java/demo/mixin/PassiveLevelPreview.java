package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.widgets.buttons.LevelButton;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance;
import demo.PassiveExperience;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LevelButton.class, remap = false)
abstract class PassiveLevelPreview {
    @Shadow @Final private DragonAbilityInstance ability;

    @Inject(method = "getExperienceModification", at = @At("RETURN"), cancellable = true)
    private void malzeno$previewLevelChange(CallbackInfoReturnable<Integer> result) {
        var player = Minecraft.getInstance().player;
        int change = result.getReturnValueI();
        if (player == null || change == 0 || !PassiveExperience.usesLevels(ability)) return;

        int nextLevel = Math.max(0, player.experienceLevel + change);
        float progress = player.experienceProgress;
        int before = PassiveExperience.previewTotal(player.experienceLevel, progress);
        result.setReturnValue(PassiveExperience.previewTotal(nextLevel, progress) - before);
    }
}
