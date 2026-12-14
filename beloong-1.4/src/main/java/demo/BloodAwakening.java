package demo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class BloodAwakening {
    private static final String RECOVERIES = "mz_blood_awakening_recoveries";
    private static final int REQUIRED_RECOVERIES = 3;
    private static final int DURATION = 600;
    private static final String HEALTH_STACKS = "mz_blood_awakening_health_stacks";
    private static final ResourceLocation HEALTH_BONUS = ResourceLocation.fromNamespaceAndPath("malzeno", "blood_awakening_health");
    private static final int MAX_HEALTH_STACKS = 4;
    private static final double HEALTH_PER_STACK = 0.05;

    private BloodAwakening() {}

    public static void recordRecovery(LivingEntity entity, float restored) {
        if (!(restored > 0) || !(entity instanceof ServerPlayer player) || !FormIds.owns(player)
            || Options.level(player, "blood_awakening") <= 0) return;
        var data = player.getPersistentData();
        if (player.isAlive() && Malzeno.enhancementActive(player)) {
            int stacks = data.getInt(HEALTH_STACKS);
            if (stacks < MAX_HEALTH_STACKS) data.putInt(HEALTH_STACKS, stacks + 1);
            refreshHealthBonus(player);
        }
        int count = data.getInt(RECOVERIES) + 1;
        if (count >= REQUIRED_RECOVERIES) {
            data.remove(RECOVERIES);
            player.addEffect(new MobEffectInstance(Assets.BLOOD_AWAKENING, DURATION, 0, false, false, true));
        } else {
            data.putInt(RECOVERIES, count);
        }
    }

    static void refreshHealthBonus(ServerPlayer player) {
        int stacks = player.getPersistentData().getInt(HEALTH_STACKS);
        if (stacks <= 0) return;
        if (!player.isAlive() || !FormIds.owns(player) || !Malzeno.enhancementActive(player)) {
            clearHealthBonus(player);
            return;
        }
        var attribute = player.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) return;
        double amount = Math.min(stacks, MAX_HEALTH_STACKS) * HEALTH_PER_STACK;
        var current = attribute.getModifier(HEALTH_BONUS);
        if (current == null || current.amount() != amount) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(
                HEALTH_BONUS, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void clearHealthBonus(ServerPlayer player) {
        player.getPersistentData().remove(HEALTH_STACKS);
        var attribute = player.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null && attribute.removeModifier(HEALTH_BONUS) && player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }
}
