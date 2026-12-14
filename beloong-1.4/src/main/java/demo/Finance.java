package demo;

import demo.mixin.FinanceEffectDuration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class Finance {
    private static final int STANDARD_DURATION = 30 * 20;
    private static final String CAPITAL_OWNER = "mz_finance_capital_owner";
    private static final String BAD_DEBT_OWNER = "mz_finance_bad_debt_owner";
    private static final String BAD_DEBT = "mz_finance_bad_debt";
    private static final String INTEREST_COUNT = "mz_finance_interest_count";
    private static final String INTEREST_NEXT = "mz_finance_interest_next";
    private static final String MARGIN_NEXT = "mz_finance_margin_next";
    private static final String LEVERAGE_NEXT = "mz_finance_leverage_next";
    private static final String FREEZE_EXTENDED = "mz_finance_freeze_extended";
    private static final String EXTENDED = "mz_finance_extended";
    private static final TagKey<Item> DISABLED_ITEMS = TagKey.create(Registries.ITEM, id("finance_disabled_items"));
    private static final TagKey<Item> INSTANT_CONSUMABLES = TagKey.create(Registries.ITEM, id("finance_instant_consumables"));
    private static final TagKey<MobEffect> PROTECTED_EFFECTS = TagKey.create(Registries.MOB_EFFECT, id("finance_protected_effects"));
    private static final TagKey<MobEffect> INTERNAL_EFFECTS = TagKey.create(Registries.MOB_EFFECT, id("finance_internal_effects"));
    private static final ResourceKey<DamageType> DERIVED = ResourceKey.create(Registries.DAMAGE_TYPE, id("finance_derived"));
    private static final ResourceKey<DamageType> LIQUIDATION = ResourceKey.create(Registries.DAMAGE_TYPE, id("finance_liquidation"));
    private static final Map<LivingEntity, PendingHit> PENDING_HITS = new WeakHashMap<>();
    private static final Map<LivingEntity, ArrayDeque<Settlement>> SETTLEMENTS = new WeakHashMap<>();
    private static final ResourceLocation TAKEOVER = id("finance_takeover");

    enum Role {
        CAPITAL("capital_strangulation", 0xDAA957, Items.IRON_BLOCK),
        DEPRECIATION("asset_depreciation", 0x9065B3, Items.ENCHANTED_BOOK),
        INTEREST("debt_interest", 0x76B165, Items.EXPERIENCE_BOTTLE),
        INFLATION("hyperinflation", 0xCA515F, Items.ENCHANTED_GOLDEN_APPLE),
        DEFAULT("credit_default", 0xE4C270, Items.TOTEM_OF_UNDYING),
        FREEZE("asset_freeze", 0x80CCE4, Items.NETHER_STAR, 5 * 20),
        BAD_DEBT("legacy_bad_debt", 0x515694, Items.ECHO_SHARD, 5 * 20),
        LIQUIDITY("liquidity_crisis", 0x317C9F, Items.HEART_OF_THE_SEA),
        EXTENSION("debt_extension", 0xB66FAF, Items.DRAGON_BREATH, 8 * 20),
        LEVERAGE("leveraged_liquidation", 0x9C5968, Items.HEAVY_CORE),
        CRISIS("systemic_financial_crisis", 0x3E2858, Items.DRAGON_EGG);

        final DeferredHolder<MobEffect, MobEffect> effect;
        final Item item;
        final int duration;

        Role(String name, int color, Item item) {
            this(name, color, item, STANDARD_DURATION);
        }

        Role(String name, int color, Item item, int duration) {
            this.item = item;
            this.duration = duration;
            effect = Assets.EFFECTS.register(name, () -> createEffect(name, color));
        }
    }

    enum Combination {
        TAKEOVER("hostile_takeover", 0xD5AA54, Items.GOLD_BLOCK, Role.DEPRECIATION, Role.CAPITAL, 2),
        SPIRAL("debt_spiral", 0xC96069, Items.ENCHANTED_GOLDEN_APPLE, Role.INTEREST, Role.INFLATION, 0),
        CASH_FLOW("cash_flow_breakdown", 0x74A4BD, Items.NETHER_STAR, Role.CAPITAL, Role.FREEZE, 3),
        CROSS_DEFAULT("cross_default", 0x6663A7, Items.ECHO_SHARD, Role.LEVERAGE, Role.BAD_DEBT, 0),
        FAILED_RESTRUCTURING("failed_restructuring", 0x756277, Items.NETHERITE_BLOCK, Role.EXTENSION, Role.CAPITAL, 5);

        final DeferredHolder<MobEffect, MobEffect> effect;
        final Item icon;
        final Role first;
        final Role second;
        final int minimumCapital;

        Combination(String name, int color, Item icon, Role first, Role second, int minimumCapital) {
            effect = Assets.EFFECTS.register(name, () -> new MobEffect(MobEffectCategory.HARMFUL, color) {});
            this.icon = icon;
            this.first = first;
            this.second = second;
            this.minimumCapital = minimumCapital;
        }
    }

    private static final List<Combination> COMBINATIONS = List.of(Combination.values());
    private static final Set<ResourceLocation> COMBINATION_IDS = Set.copyOf(
        COMBINATIONS.stream().map(combo -> combo.effect.getId()).toList());
    private static final Set<ResourceLocation> FINANCE_EFFECT_IDS = Set.copyOf(
        java.util.stream.Stream.concat(Arrays.stream(Role.values()).map(role -> role.effect.getId()),
            COMBINATION_IDS.stream()).toList());
    static final List<Item> CAPITAL_ICONS = List.of(Items.IRON_BLOCK, Items.GOLD_BLOCK, Items.EMERALD_BLOCK,
        Items.DIAMOND_BLOCK, Items.NETHERITE_BLOCK);
    private static final List<Role> CRISIS_EFFECTS = List.of(Role.DEPRECIATION, Role.INTEREST, Role.INFLATION);

    private record PendingHit(DamageSource source, float before, float interest) {}
    private enum SettlementKind { MARGIN, LEVERAGE, BAD_DEBT, LIQUIDATION }
    private record Settlement(float amount, UUID owner, long expires, SettlementKind kind, ResourceKey<Level> dimension) {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("malzeno", path);
    }

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Finance::incoming);
        bus.addListener(EventPriority.LOWEST, Finance::beforeDamage);
        bus.addListener(Finance::afterDamage);
        bus.addListener(Finance::heal);
        bus.addListener(EventPriority.LOWEST, Finance::startUse);
        bus.addListener(Finance::freezeInstantUse);
        bus.addListener(Finance::freezeInstantBlockUse);
        bus.addListener(EventPriority.LOWEST, Finance::effectAdded);
        bus.addListener(EventPriority.LOWEST, Finance::effectExpired);
        bus.addListener(Finance::effectParticles);
        bus.addListener(Finance::entityTick);
        bus.addListener(Finance::settlePending);
    }

    private static int capital(LivingEntity target) {
        var effect = target.getEffect(Role.CAPITAL.effect);
        return effect == null ? 0 : Math.clamp(effect.getAmplifier() + 1, 1, 5);
    }

    private static boolean has(LivingEntity target, Role role) {
        return target.hasEffect(role.effect);
    }

    private static boolean eligibleTarget(LivingEntity target) {
        return target.isAlive() && !target.isInvulnerable()
            && (!(target instanceof Player player) || FinanceThrow.PVP.get() && !player.isSpectator() && !player.isCreative());
    }

    static boolean applyThrow(ServerPlayer owner, LivingEntity target, ItemStack stack) {
        if (!eligibleTarget(target) || stack.is(DISABLED_ITEMS)) return false;
        int tier = CAPITAL_ICONS.indexOf(stack.getItem()) + 1;
        if (tier > 0) return applyCapital(owner, target, tier);
        for (Role role : Role.values()) {
            if (role == Role.CAPITAL || !stack.is(role.item)) continue;
            if (role == Role.DEPRECIATION) {
                var enchantments = stack.get(DataComponents.STORED_ENCHANTMENTS);
                if (enchantments == null || enchantments.keySet().stream().noneMatch(e -> e.is(Enchantments.MENDING)))
                    return false;
            }
            if (role == Role.CRISIS && !FinanceThrow.DRAGON_EGG.get()) return false;
            if (!apply(owner, target, role, role.duration)) return false;
            if (role == Role.EXTENSION) extend(target, false);
            if (role == Role.CRISIS) spreadCrisis(owner, target);
            return true;
        }
        return false;
    }

    private static boolean applyCapital(ServerPlayer owner, LivingEntity target, int tier) {
        int previous = capital(target);
        if (previous > tier) return false;
        if (!replace(owner, target, Role.CAPITAL.effect, tier - 1, STANDARD_DURATION)) return false;
        target.getPersistentData().putUUID(CAPITAL_OWNER, owner.getUUID());
        if (tier >= 4) dispel(target);
        activateCombinations(owner, target, Role.CAPITAL);
        return true;
    }

    private static boolean apply(ServerPlayer owner, LivingEntity target, Role role, int ticks) {
        boolean newEffect = !has(target, role);
        if (!replace(owner, target, role.effect, 0, ticks)) return false;
        var data = target.getPersistentData();
        if (newEffect && role == Role.INTEREST) {
            data.remove(INTEREST_COUNT);
            data.remove(INTEREST_NEXT);
        }
        if (newEffect && role == Role.BAD_DEBT) data.remove(BAD_DEBT);
        if (role == Role.BAD_DEBT) data.putUUID(BAD_DEBT_OWNER, owner.getUUID());
        if (newEffect && role == Role.FREEZE) data.remove(FREEZE_EXTENDED);
        activateCombinations(owner, target, role);
        return true;
    }

    private static boolean replace(ServerPlayer owner, LivingEntity target, DeferredHolder<MobEffect, MobEffect> type,
            int amplifier, int ticks) {
        var previous = target.getEffect(type);
        if (previous != null && previous.isInfiniteDuration()) return false;
        if (previous != null && previous.getAmplifier() == amplifier) ticks = Math.max(ticks, previous.getDuration());
        // Jade reads visible effect instances. Suppress particles separately through NeoForge.
        var next = new MobEffectInstance(type, ticks, amplifier, false, true, true);
        // Ask the normal applicability hook before doing an exact refresh. A stronger effect must not leave a hidden lower tier.
        if (previous == null) {
            if (!target.addEffect(next, owner)) return false;
        } else {
            if (!target.canBeAffected(next)) return false;
            target.forceAddEffect(next, owner);
            if (previous.getAmplifier() != amplifier) clearExtension(target, next);
        }
        return true;
    }

    private static void activateCombinations(ServerPlayer owner, LivingEntity target, Role applied) {
        if (!FinanceThrow.COMBOS.get()) return;
        int tier = capital(target);
        for (var combo : COMBINATIONS) {
            if ((applied != combo.first && applied != combo.second) || tier < combo.minimumCapital
                    || !has(target, combo.first) || !has(target, combo.second)) continue;
            int duration = STANDARD_DURATION;
            if (combo == Combination.CASH_FLOW) {
                var freeze = target.getEffect(Role.FREEZE.effect);
                extendFreeze(target, freeze);
                duration = freeze.isInfiniteDuration() ? STANDARD_DURATION : freeze.getDuration();
            }
            if (!replace(owner, target, combo.effect, 0, duration)) continue;
            if (combo == Combination.FAILED_RESTRUCTURING && applied == Role.CAPITAL) extend(target, true);
        }
    }

    private static boolean hasCombination(LivingEntity target, Combination combo) {
        return target.hasEffect(combo.effect) && FinanceThrow.COMBOS.get();
    }

    private static boolean isCombination(MobEffectInstance effect) {
        return effect.getEffect().unwrapKey().map(ResourceKey::location).filter(COMBINATION_IDS::contains).isPresent();
    }

    private static void spreadCrisis(ServerPlayer owner, LivingEntity target) {
        for (Role role : CRISIS_EFFECTS) apply(owner, target, role, role.duration);
        for (LivingEntity nearby : target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6),
                e -> e != target && e.distanceToSqr(target) <= 36 && eligibleTarget(e) && Combat.hostile(owner, e))) {
            for (Role role : CRISIS_EFFECTS) apply(owner, nearby, role, role.duration / 2);
        }
    }

    private static void dispel(LivingEntity target) {
        for (MobEffectInstance effect : List.copyOf(target.getActiveEffects())) {
            if (effect.getEffect().value().isBeneficial() && modifiable(effect) && target.removeEffect(effect.getEffect())) return;
        }
    }

    private static boolean modifiable(MobEffectInstance effect) {
        return !effect.isInfiniteDuration() && effect.getDuration() > 0
            && !effect.getEffect().is(PROTECTED_EFFECTS) && !effect.getEffect().is(INTERNAL_EFFECTS)
            && !isCombination(effect);
    }

    private static void extend(LivingEntity target, boolean capitalOnly) {
        var data = target.getPersistentData();
        var extended = data.getCompound(EXTENDED);
        long now = target.level().getGameTime();
        for (var effect : List.copyOf(target.getActiveEffects())) {
            if (!modifiable(effect) || effect.is(Role.EXTENSION.effect)
                    || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) continue;
            if (capitalOnly && !effect.is(Role.CAPITAL.effect)) continue;
            if (effect.is(MobEffects.DARKNESS) && data.getLong("mz_sand_until") > now) continue;
            String key = effect.getEffect().value().getDescriptionId();
            if (extended.contains(key)) continue;
            int duration = effect.getDuration() + Math.min(200, effect.getDuration() * 3 / 10);
            if (duration == effect.getDuration()) continue;
            changeDuration(effect, duration);
            Combat.syncMark((ServerLevel) target.level(), target, effect.getEffect());
            extended.putBoolean(key, true);
        }
        data.put(EXTENDED, extended);
    }

    private static void extendFreeze(LivingEntity target, MobEffectInstance effect) {
        var data = target.getPersistentData();
        if (!modifiable(effect) || data.getBoolean(FREEZE_EXTENDED)) return;
        changeDuration(effect, effect.getDuration() + 40);
        Combat.syncMark((ServerLevel) target.level(), target, Role.FREEZE.effect);
        data.putBoolean(FREEZE_EXTENDED, true);
    }

    static boolean derived(DamageSource source) {
        return source.is(DERIVED) || source.is(LIQUIDATION);
    }

    private static boolean active(DamageSource source) {
        if (derived(source) || !(source.getEntity() instanceof LivingEntity)) return false;
        return source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
            || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.STING)
            || source.is(DamageTypes.SONIC_BOOM) || source.is(DamageTypesCB.SKILL)
            || source.is(DamageTypesCB.CHARGED) || source.getDirectEntity() instanceof Projectile;
    }

    private static void incoming(LivingIncomingDamageEvent event) {
        var target = event.getEntity();
        if (target.level().isClientSide() || derived(event.getSource()) || event.getSource().is(DamageTypesCB.BLOODBLIGHT)) return;
        int tier = capital(target);
        boolean weakened = event.getSource().getEntity() instanceof LivingEntity attacker && capital(attacker) >= 2;
        if (tier > 0 || weakened) event.setAmount(event.getAmount() * (1 + .10f * tier) * (weakened ? .85f : 1));
    }

    private static void beforeDamage(LivingDamageEvent.Pre event) {
        var target = event.getEntity();
        if (target.level().isClientSide() || event.getNewDamage() <= 0 || derived(event.getSource())) return;
        boolean attacking = active(event.getSource());
        float interest = 0;
        long now = target.level().getGameTime();
        var data = target.getPersistentData();
        if (attacking && has(target, Role.INTEREST) && data.getLong(INTEREST_NEXT) <= now) {
            int count = Math.min(5, data.getInt(INTEREST_COUNT) + 1);
            float combo = hasCombination(target, Combination.SPIRAL) ? 1.5f : 1f;
            float percent = Math.min(.05f, .01f * count * combo);
            interest = event.getNewDamage() * percent;
            event.setNewDamage(event.getNewDamage() + interest);
            data.putInt(INTEREST_COUNT, count);
            data.putLong(INTEREST_NEXT, now + 10);
        }
        if (interest > 0 || has(target, Role.BAD_DEBT) || attacking
                && event.getSource().getEntity() instanceof LivingEntity source && has(source, Role.LEVERAGE)) {
            PENDING_HITS.put(target, new PendingHit(event.getSource(), target.getHealth(), interest));
        }
    }

    private static void afterDamage(LivingDamageEvent.Post event) {
        var target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level) || derived(event.getSource())) return;
        FinanceThrow.recordDamage(event);
        var hit = PENDING_HITS.remove(target);
        float healthDamage = event.getNewDamage();
        if (hit != null && hit.source() == event.getSource()) {
            healthDamage = Math.min(hit.before(), Math.max(0, healthDamage - hit.interest()));
        }
        if (healthDamage > 0 && has(target, Role.BAD_DEBT)) recordDebt(target, healthDamage);
        if (event.getNewDamage() <= 0 || !active(event.getSource())
                || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) return;
        long now = level.getGameTime();
        if (capital(attacker) >= 3) chargeMargin(attacker, now);
        var data = attacker.getPersistentData();
        if (healthDamage > 0 && has(attacker, Role.LEVERAGE) && data.getLong(LEVERAGE_NEXT) <= now) {
            data.putLong(LEVERAGE_NEXT, now + 10);
            queue(attacker, healthDamage * .15f, null, SettlementKind.LEVERAGE);
        }
        if (capital(target) == 5 && attacker instanceof ServerPlayer player && FinanceThrow.enabled(player)
                && target.isAlive() && Combat.hostile(player, target)
                && target.getPersistentData().hasUUID(CAPITAL_OWNER)
                && target.getPersistentData().getUUID(CAPITAL_OWNER).equals(player.getUUID())
                && eligibleTarget(target) && target.getHealth() <= target.getMaxHealth() * (float) threshold(target)
                && target.removeEffect(Role.CAPITAL.effect)) {
            queue(target, target.getHealth(), player.getUUID(), SettlementKind.LIQUIDATION);
        }
    }

    private static double threshold(LivingEntity target) {
        long count = target.getActiveEffects().stream().filter(effect ->
            (effect.isInfiniteDuration() || effect.getDuration() > 0) && !effect.is(Role.CAPITAL.effect)
                && !effect.getEffect().is(INTERNAL_EFFECTS) && !isCombination(effect)
                && effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL).count();
        double cap = target instanceof Player ? FinanceThrow.PVP_LIMIT.get()
            : target.getType().is(Tags.EntityTypes.BOSSES) ? FinanceThrow.BOSS_LIMIT.get() : .40;
        return Math.min(cap, .05 + .05 * count);
    }

    private static void chargeMargin(LivingEntity target, long now) {
        var data = target.getPersistentData();
        if (data.getLong(MARGIN_NEXT) > now) return;
        data.putLong(MARGIN_NEXT, now + 20);
        if (target instanceof Player player) {
            var food = player.getFoodData();
            float saturation = food.getSaturationLevel();
            food.setSaturation(Math.max(0, saturation - 1));
            if (saturation <= 0) food.setFoodLevel(Math.max(0, food.getFoodLevel() - 1));
        } else {
            queue(target, .5f, null, SettlementKind.MARGIN);
        }
    }

    private static void recordDebt(LivingEntity target, float damage) {
        var data = target.getPersistentData();
        data.putFloat(BAD_DEBT, data.getFloat(BAD_DEBT) + damage);
    }

    private static void heal(LivingHealEvent event) {
        if (!event.getEntity().level().isClientSide() && has(event.getEntity(), Role.INFLATION)) {
            event.setAmount(event.getAmount() * .20f);
        }
    }

    public static boolean inflation(LivingEntity target) {
        return !target.level().isClientSide() && has(target, Role.INFLATION);
    }

    public static boolean frozen(LivingEntity target) {
        return has(target, Role.FREEZE);
    }

    public static boolean depreciated(LivingEntity target) {
        return target != null && has(target, Role.DEPRECIATION)
            && (!(target instanceof Player) || FinanceThrow.PVP_WEAR.get());
    }

    public static boolean creditDefault(LivingEntity target) {
        return !target.level().isClientSide() && has(target, Role.DEFAULT);
    }

    public static void changeDuration(MobEffectInstance effect, int duration) {
        ((FinanceEffectDuration) (Object) effect).mzSetDuration(duration);
    }

    private static void startUse(LivingEntityUseItemEvent.Start event) {
        var target = event.getEntity();
        if (target.level().isClientSide()) return;
        var item = event.getItem();
        if (has(target, Role.FREEZE) && (item.getUseAnimation() == UseAnim.DRINK || item.getUseAnimation() == UseAnim.EAT
                || item.has(DataComponents.FOOD))) {
            event.setCanceled(true);
        } else if (capital(target) >= 3) {
            chargeMargin(target, target.level().getGameTime());
        }
    }

    private static void freezeInstantUse(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().is(INSTANT_CONSUMABLES) && frozen(event.getEntity())) event.setCanceled(true);
    }

    private static void freezeInstantBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().is(INSTANT_CONSUMABLES) && frozen(event.getEntity())) event.setUseItem(TriState.FALSE);
    }

    private static void effectAdded(MobEffectEvent.Added event) {
        var target = event.getEntity();
        if (target.level().isClientSide()) return;
        var effect = event.getEffectInstance();
        var previous = event.getOldEffectInstance();
        if (previous == null || previous.getAmplifier() != effect.getAmplifier()) clearExtension(target, effect);
        if (capital(target) >= 4 && effect.getEffect().value().isBeneficial() && modifiable(effect)) {
            changeDuration(effect, Math.max(1, effect.getDuration() / 2));
        }
    }

    private static void effectParticles(EffectParticleModificationEvent event) {
        var effect = event.getEffect().getEffect();
        if (effect.unwrapKey().map(ResourceKey::location).filter(FINANCE_EFFECT_IDS::contains).isPresent()) {
            event.setVisible(false);
        }
    }

    private static void effectExpired(MobEffectEvent.Expired event) {
        var target = event.getEntity();
        if (!(target.level() instanceof ServerLevel) || !event.getEffectInstance().is(Role.BAD_DEBT.effect)) return;
        var data = target.getPersistentData();
        float amount = data.getFloat(BAD_DEBT) * .25f;
        if (amount > 0) {
            UUID owner = data.hasUUID(BAD_DEBT_OWNER) ? data.getUUID(BAD_DEBT_OWNER) : null;
            queue(target, amount, owner, SettlementKind.BAD_DEBT);
        }
    }

    private static void entityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity target) || target.level().isClientSide()) return;
        PENDING_HITS.remove(target);
        var armor = target.getAttribute(Attributes.ARMOR);
        if (armor == null) return;
        var armorReduction = armor.getModifier(TAKEOVER);
        if (!hasCombination(target, Combination.TAKEOVER)) {
            if (armorReduction != null) armor.removeModifier(TAKEOVER);
            return;
        }
        // Preserve ten additional percentage points even while depreciation is multiplying armor by 0.70.
        double factor = has(target, Role.DEPRECIATION) ? -.10 / .70 : -.10;
        if (armorReduction != null && armorReduction.amount() == factor) return;
        if (armorReduction != null) armor.removeModifier(TAKEOVER);
        armor.addTransientModifier(new AttributeModifier(TAKEOVER, factor,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void clearExtension(LivingEntity target, MobEffectInstance effect) {
        target.getPersistentData().getCompound(EXTENDED).remove(effect.getEffect().value().getDescriptionId());
    }

    private static void queue(LivingEntity target, float amount, UUID owner, SettlementKind kind) {
        var pending = SETTLEMENTS.computeIfAbsent(target, key -> new ArrayDeque<>());
        if (pending.stream().noneMatch(entry -> entry.kind() == kind)) {
            pending.add(new Settlement(amount, owner, target.level().getGameTime() + 30, kind, target.level().dimension()));
        }
    }

    private static void settlePending(ServerTickEvent.Post event) {
        // Damage handlers can queue new work. Visit a stable snapshot of the currently pending targets.
        for (var target : new HashSet<>(SETTLEMENTS.keySet())) {
            var pending = SETTLEMENTS.get(target);
            if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || target.isRemoved()) {
                SETTLEMENTS.remove(target);
                continue;
            }
            long now = level.getGameTime();
            var settlement = pending.peek();
            if (settlement.expires() < now || !settlement.dimension().equals(level.dimension())) {
                pending.remove();
            } else if (target.invulnerableTime <= 10) {
                pending.remove();
                settle(target, level, settlement);
            }
            if (pending.isEmpty()) SETTLEMENTS.remove(target);
        }
    }

    private static void settle(LivingEntity target, ServerLevel level, Settlement settlement) {
        if (settlement.kind() == SettlementKind.BAD_DEBT && has(target, Role.BAD_DEBT)) return;
        var owner = settlement.owner() == null ? null : level.getPlayerByUUID(settlement.owner());
        boolean liquidation = settlement.kind() == SettlementKind.LIQUIDATION;
        if (liquidation && (!(owner instanceof ServerPlayer player) || !FinanceThrow.enabled(player) || !Combat.hostile(player, target)
                || !eligibleTarget(target))) return;
        var type = liquidation ? LIQUIDATION : DERIVED;
        var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        var source = new DamageSource(holder, owner);
        float before = target.getHealth();
        target.hurt(source, liquidation ? Math.min(before, settlement.amount()) : settlement.amount());
        // 坏账返伤若把目标压到斩杀线以下，直接进入清算。
        if (settlement.kind() == SettlementKind.BAD_DEBT && target.isAlive() && target.getHealth() > 0
                && eligibleTarget(target)
                && target.getHealth() <= target.getMaxHealth() * (float) threshold(target)) {
            var liquidationType = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(LIQUIDATION);
            target.hurt(new DamageSource(liquidationType, owner), target.getHealth());
        }
        if (settlement.kind() == SettlementKind.LEVERAGE && hasCombination(target, Combination.CROSS_DEFAULT)
                && has(target, Role.BAD_DEBT)) {
            recordDebt(target, Math.max(0, before - target.getHealth()));
        }
    }

    static java.util.List<String> keys() {
        var list = new java.util.ArrayList<String>();
        for (var role : Role.values()) list.add(role.effect.getId().getPath());
        for (var combo : Combination.values()) list.add(combo.effect.getId().getPath());
        return list;
    }

    static boolean isFinanceEffect(String path) {
        for (var role : Role.values()) if (role.effect.getId().getPath().equals(path)) return true;
        for (var combo : Combination.values()) if (combo.effect.getId().getPath().equals(path)) return true;
        return false;
    }

    static boolean grant(ServerPlayer player, String key, int seconds, int level) {
        for (var role : Role.values()) {
            if (role.effect.getId().getPath().equals(key)) {
                player.addEffect(new MobEffectInstance(role.effect, seconds * 20, Math.max(0, level - 1), false, true, true));
                return true;
            }
        }
        for (var combo : Combination.values()) {
            if (combo.effect.getId().getPath().equals(key)) {
                player.addEffect(new MobEffectInstance(combo.effect, seconds * 20, Math.max(0, level - 1), false, true, true));
                return true;
            }
        }
        return false;
    }

    private static MobEffect createEffect(String name, int color) {
        var effect = new MobEffect(MobEffectCategory.HARMFUL, color) {};
        var operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        if (name.equals("asset_depreciation")) {
            effect.addAttributeModifier(Attributes.ARMOR, id("finance_armor"), -.30, operation)
                .addAttributeModifier(Attributes.ARMOR_TOUGHNESS, id("finance_toughness"), -.30, operation);
        } else if (name.equals("liquidity_crisis")) {
            effect.addAttributeModifier(Attributes.MOVEMENT_SPEED, id("finance_movement"), -.30, operation)
                .addAttributeModifier(NeoForgeMod.SWIM_SPEED, id("finance_swim"), -.30, operation)
                .addAttributeModifier(Attributes.ATTACK_SPEED, id("finance_attack_speed"), -.30, operation);
        }
        return effect;
    }
}
