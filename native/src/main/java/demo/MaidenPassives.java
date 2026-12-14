package demo;

import by.dragonsurvivalteam.dragonsurvival.registry.DSEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class MaidenPassives {
    private static final net.minecraft.resources.ResourceLocation ANIMALS =
        net.minecraft.resources.ResourceLocation.parse("dragonsurvival:animals");

    private MaidenPassives() {}

    // A saved dragon aura may outlive the species change. Leave unrelated fears intact.
    static void clearAnimalFear(ServerPlayer player) {
        if (!disguised(player)) return;
        player.getExistingData(by.dragonsurvivalteam.dragonsurvival.registry.attachments.DSDataAttachments.FEAR)
            .ifPresent(fear -> {
                var aura = fear.get(ANIMALS);
                if (aura != null) fear.remove(player, aura);
            });
    }

    public static boolean disguised(Player player) {
        return Malzeno.species(player).equals("malzeno:maiden");
    }

    static void switched(ServerPlayer player) {
        clearAnimalFear(player);
        if (disguised(player)) player.removeEffect(DSEffects.HUNTER_OMEN);
    }
}
