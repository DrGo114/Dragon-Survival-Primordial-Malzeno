package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

final class DragonDamage {
    static final String THROW_SNAPSHOT = "mz_throw_damage";
    private static JsonObject curves;
    private static float tuning;

    private DragonDamage() {}

    static void configure(JsonObject config) {
        curves = config.getAsJsonObject("curves");
        tuning = config.get("multiplier").getAsFloat();
        for (var entry : curves.entrySet()) {
            if (entry.getValue().getAsJsonArray().size() != 4) {
                throw new IllegalArgumentException("Invalid dragon damage curve: " + entry.getKey());
            }
        }
    }

    static double growth(ServerPlayer player) {
        return DragonStateProvider.getData(player).getGrowth();
    }

    static float amount(ServerPlayer player, String curve) {
        return amount(growth(player), curve);
    }

    static float referenceAmount(ServerPlayer player, JsonObject move, boolean charged) {
        var reference = move.getAsJsonObject("damage_reference");
        float multiplier = charged ? reference.get("charge_multiplier").getAsFloat() : 1f;
        return amount(player, reference.get("curve").getAsString()) * multiplier;
    }

    static float amount(double growth, String curve) {
        var values = curves.getAsJsonArray(curve);
        float first = values.get(0).getAsFloat();
        float at200 = values.get(1).getAsFloat();
        float at250 = values.get(2).getAsFloat();
        float at300 = values.get(3).getAsFloat();
        return interpolate(growth, first, at200, at250, at300) * tuning;
    }

    static float interpolate(double growth, float first, float at200, float at250, float at300) {
        if (growth <= 200) {
            double low = growthDamageScale(10);
            double progress = (growthDamageScale(growth) - low) / (growthDamageScale(200) - low);
            return lerp(first, at200, progress);
        }
        if (growth <= 250) return lerp(at200, at250, (growth - 200) / 50);
        return lerp(at250, at300, (growth - 250) / 50);
    }

    static float growthDamageScale(double growth) {
        double scale;
        if (growth < 25) scale = .55 + (growth - 10) / 15 * .15;
        else if (growth < 40) scale = .70 + (growth - 25) / 15 * .15;
        else if (growth < 60) scale = .85 + (growth - 40) / 20 * .15;
        else scale = 1 + (growth - 60) / 240;
        return (float) (Math.clamp(scale, .55, 2) * 1.20);
    }

    private static float lerp(float start, float end, double progress) {
        return (float) (start + (end - start) * Math.clamp(progress, 0, 1));
    }

    static float thrownItemDamage(ServerPlayer player, ItemStack stack, boolean heavy) {
        return amount(player, heavy ? "throw_heavy" : "throw_item") + weaponDamage(stack);
    }

    static float weaponDamage(ItemStack stack) {
        double[] modifiers = {0, 0, 1};
        boolean[] hasAttack = {false};
        stack.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (!attribute.equals(Attributes.ATTACK_DAMAGE)) return;
            hasAttack[0] = true;
            switch (modifier.operation()) {
                case ADD_VALUE -> modifiers[0] += modifier.amount();
                case ADD_MULTIPLIED_BASE -> modifiers[1] += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> modifiers[2] *= 1 + modifier.amount();
            }
        });
        return hasAttack[0] ? (float) Math.max(0, (1 + modifiers[0]) * (1 + modifiers[1]) * modifiers[2]) : 0;
    }
}
