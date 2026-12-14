package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonSizeHandler;
import demo.FormIds;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonSizeHandler.class, remap = false)
abstract class PrimordialWidth {
    // Pose checks and actual size updates must use the same post-scale width.
    @Inject(method = "calculateDimensions", at = @At("RETURN"), cancellable = true)
    private static void malzeno$limitWidth(DragonStateHandler dragon, Player player, Pose pose,
                                           CallbackInfoReturnable<EntityDimensions> result) {
        EntityDimensions size = result.getReturnValue();
        if (size.width() <= 0.78f || !dragon.isDragon() || !FormIds.PRIMORDIAL.equals(dragon.speciesId().toString())) return;
        switch (dragon.stageId().getPath()) {
            case "newborn", "young", "adult" -> { }
            case "ancient", "archean", "progenitor" -> {
                // Stage changes can widen the body in one tick, even in a narrow passage.
                if (player == null || player.getBbWidth() != 0.78f
                    || player.level().noCollision(player, size.makeBoundingBox(player.position()).deflate(1e-6))) return;
            }
            default -> { return; }
        }
        result.setReturnValue(new EntityDimensions(0.78f, size.height(), size.eyeHeight(), size.attachments(), size.fixed()));
    }

    @Inject(method = "handleLerpGrowthAndPose", at = @At("TAIL"))
    private static void malzeno$retryExpansion(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre event,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        Player p = event.getEntity();
        if (p.getBbWidth() != 0.78f || p.tickCount % 5 != 0 || !FormIds.PRIMORDIAL.equals(FormIds.species(p))) return;
        var h = by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p);
        switch (h.stageId().getPath()) {
            case "ancient", "archean", "progenitor" -> {
                if (DragonSizeHandler.calculateDimensions(h, p, p.getPose()).width() > 0.78f) p.refreshDimensions();
            }
        }
    }
}
