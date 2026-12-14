package demo;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

public final class Passives {
    private static final float[] TYRANT = {0, .02f, .05f, .07f, .10f, .13f, .18f};
    private static final String SELF_BLOOD_UNTIL = "mz_self_blood_until";
    private static final String BLOODBLIGHT_UNTIL = "mz_blood";
    private static final String BLOODBLIGHT_NEXT = "mz_blood_next";
    private static final TagKey<DamageType> PHYSICAL = TagKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("malzeno", "physical"));
    private static final TagKey<MobEffect> TYRANT_IMMUNE = TagKey.create(Registries.MOB_EFFECT,
        ResourceLocation.fromNamespaceAndPath("malzeno", "tyrant_immune"));

    private Passives() {}

    public static boolean isMalzeno(Player player) {
        String species = Malzeno.species(player);
        return species.equals("malzeno:primordial") || species.equals("malzeno:maiden");
    }

    static boolean hasScales(Player player) {
        return isMalzeno(player) && Options.level(player, "immaculate_scales") > 0;
    }

    public static boolean hasHunterInstinct(Player player) {
        return isMalzeno(player) && Options.level(player, "hunter_instinct") > 0;
    }

    static void preventControl(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player && isMalzeno(player)
                && event.getEffectInstance().getEffect().is(TYRANT_IMMUNE)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    static void shortenAilment(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !hasScales(player)) return;
        var incoming = event.getEffectInstance();
        if (incoming.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && incoming.getDuration() > 0) {
            Finance.changeDuration(incoming, ailmentDuration(incoming.getDuration()));
        }
    }

    private static int ailmentDuration(int ticks) {
        return Math.max(1, (int) (ticks * 65L / 100));
    }

    static void clearControl(ServerPlayer player) {
        if (!isMalzeno(player)) return;
        if (player.getTicksFrozen() > 0) player.setTicksFrozen(0);
        if (player.tickCount % 20 == 0) {
            for (var effect : player.getActiveEffects().stream().map(instance -> instance.getEffect())
                    .filter(holder -> holder.is(TYRANT_IMMUNE)).toList()) {
                player.removeEffect(effect);
            }
        }
    }

    // Only the external timer can spread or be consumed by a cross slash.
    static boolean infected(LivingEntity target) {
        long until = target.getPersistentData().getLong(BLOODBLIGHT_UNTIL);
        return until > 0 && until >= target.level().getGameTime()
            && !(target instanceof Player player && FormIds.owns(player));
    }

    static void infect(LivingEntity target) {
        if (target instanceof Player player && FormIds.owns(player)) return;
        var data = target.getPersistentData();
        long now = target.level().getGameTime();
        // Refresh the expiry without postponing an existing pulse.
        if (!infected(target) || !data.contains(BLOODBLIGHT_NEXT))
            data.putLong(BLOODBLIGHT_NEXT, now + 20);
        data.putLong(BLOODBLIGHT_UNTIL, now + 300);
    }

    static void consumeInfection(LivingEntity target) {
        target.getPersistentData().remove(BLOODBLIGHT_UNTIL);
        target.getPersistentData().remove(BLOODBLIGHT_NEXT);
    }

    static void selfBloodblight(ServerPlayer player, int ticks) {
        if (!FormIds.owns(player)) return;
        if (hasScales(player)) ticks = ailmentDuration(ticks);
        player.getPersistentData().putLong(SELF_BLOOD_UNTIL, player.level().getGameTime() + ticks);
    }

    static void updateSelfBloodblight(ServerPlayer player) {
        var data = player.getPersistentData();
        if (FormIds.owns(player)) {
            // Also discard pre-upgrade infections and infections acquired before choosing Malzeno.
            consumeInfection(player);
            if (player.hasEffect(Assets.BLOOD)) {
                selfBloodblight(player, 100);
                data.putBoolean("mz_blood_self", true);
                return;
            }
        } else {
            data.remove(SELF_BLOOD_UNTIL);
        }
        if (data.getBoolean("mz_blood_self")) {
            data.remove(SELF_BLOOD_UNTIL);
            data.remove("mz_blood_self");
        }
    }

    static boolean hasBloodblight(LivingEntity target) {
        if (target instanceof Player player && FormIds.owns(player))
            return player.getPersistentData().getLong(SELF_BLOOD_UNTIL) > player.level().getGameTime();
        return infected(target);
    }

    static void tickBloodblight(LivingEntity target) {
        if (target instanceof ServerPlayer player && isMalzeno(player)) {
            if (target.tickCount % 20 != 0 || !hasBloodblight(target)) return;
            int level = Math.clamp(Options.level(player, "blood_awakening"), 1, 5);
            float amount = Math.max(1, player.getMaxHealth() * (6 - level) / 100f);
            if (player.getHealth() > 1) player.setHealth(Math.max(1, player.getHealth() - amount));
            return;
        }
        var data = target.getPersistentData();
        if (!data.contains(BLOODBLIGHT_UNTIL)) return;
        long now = target.level().getGameTime();
        if (!infected(target)) {
            consumeInfection(target);
            return;
        }
        if (now < data.getLong(BLOODBLIGHT_NEXT)) return;
        if (now == data.getLong(BLOODBLIGHT_UNTIL)) consumeInfection(target);
        else data.putLong(BLOODBLIGHT_NEXT, now + 20);
        var holder = target.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypesCB.BLOODBLIGHT);
        target.hurt(new DamageSource(holder), target.getMaxHealth() * .03f);
    }

    static void outgoing(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (Finance.derived(source) || !(source.getEntity() instanceof ServerPlayer player) || !isMalzeno(player)) return;
        float multiplier = 1;
        if (Malzeno.bal(player) < 0) multiplier *= 1 + tyrantRate(player);
        if (player.hasEffect(Assets.BLOOD_AWAKENING)) {
            int level = Math.clamp(Options.level(player, "blood_awakening"), 0, 5);
            multiplier *= 1 + level * .05f;
        }
        var target = event.getEntity();
        if (hasHunterInstinct(player) && target.getHealth() < target.getMaxHealth() * .35f) multiplier *= 1.35f;
        event.setAmount(event.getAmount() * multiplier);
    }

    static void incoming(LivingIncomingDamageEvent event, ServerPlayer player) {
        var source = event.getSource();
        boolean scales = hasScales(player);
        if (source.is(DamageTypes.FREEZE) || scales && source.is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            return;
        }
        if (Finance.derived(source)) return;
        float multiplier = Malzeno.bal(player) > 0 ? 1 - tyrantRate(player) : 1;
        if (scales && source.is(PHYSICAL)) multiplier *= .70f;
        event.setAmount(event.getAmount() * multiplier);
    }

    private static float tyrantRate(ServerPlayer player) {
        return TYRANT[Math.clamp(Options.level(player, "heavenly_tyrant"), 0, TYRANT.length - 1)];
    }
}
