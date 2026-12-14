package demo;

import by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbility;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The original throw owns its input, projectile and inventory. This class owns eligibility and the new cooldown. */
public final class FinanceThrow {
    public static final String SKILL = "expensive_stones";
    public static final int REQUIRED_LEVEL = 67;
    private static final ResourceKey<DragonSpecies> PRIMORDIAL = ResourceKey.create(DragonSpecies.REGISTRY, net.minecraft.resources.ResourceLocation.parse(FormIds.PRIMORDIAL));
    private static final ResourceKey<DragonSpecies> MAIDEN = ResourceKey.create(DragonSpecies.REGISTRY, net.minecraft.resources.ResourceLocation.parse(FormIds.MAIDEN));
    private static final ResourceKey<DragonAbility> SKILL_KEY = ResourceKey.create(DragonAbility.REGISTRY, Finance.id(SKILL));
    private static final ResourceKey<DragonAbility> LEGACY_KEY = ResourceKey.create(DragonAbility.REGISTRY, Finance.id("dragon_lance_tales"));
    private static final String OWNER = "mz_finance_throw_owner";
    private static final String SLOT = "mz_finance_throw_slot";
    private static final String UNTIL = "mz_finance_throw_until";
    private static final String UNLOCK = "mz_finance_shared_unlock";
    private static final String COOLDOWNS = "mz_finance_throw_cooldowns";
    private static final ThreadLocal<DamageReceipt> CURRENT_THROW = new ThreadLocal<>();
    static final ModConfigSpec.BooleanValue PVP;
    static final ModConfigSpec.BooleanValue PVP_WEAR;
    static final ModConfigSpec.BooleanValue DRAGON_EGG;
    static final ModConfigSpec.BooleanValue COMBOS;
    static final ModConfigSpec.DoubleValue BOSS_LIMIT;
    static final ModConfigSpec.DoubleValue PVP_LIMIT;
    private static final ModConfigSpec CONFIG;

    static {
        var b = new ModConfigSpec.Builder();
        PVP = b.define("allowPlayerTargets", true);
        PVP_WEAR = b.define("extraPlayerEquipmentWear", false);
        DRAGON_EGG = b.comment("Dragon eggs are consumed by the throw even on a miss. Notify players before enabling.")
            .define("dragonEggCrisis", false);
        COMBOS = b.define("enableCombinations", true);
        BOSS_LIMIT = b.defineInRange("bossLiquidationThresholdCap", .10, 0, .40);
        PVP_LIMIT = b.defineInRange("playerLiquidationThresholdCap", .20, 0, .40);
        CONFIG = b.build();
    }

    static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, CONFIG, "malzeno-finance-server.toml");
    }

    static boolean enabled(ServerPlayer player) {
        return Malzeno.species(player).equals(FormIds.PRIMORDIAL) && Options.level(player, SKILL) > 0;
    }

    private static ResourceKey<DragonSpecies> skillSpecies(Player player) {
        return switch (Malzeno.species(player)) {
            case FormIds.PRIMORDIAL -> PRIMORDIAL;
            case FormIds.MAIDEN -> MAIDEN;
            default -> null;
        };
    }

    static boolean canBalanceReload(Player player) {
        return skillSpecies(player) != null && Options.level(player, SKILL) > 0;
    }

    public static void recordUnlock(ServerPlayer player, int level) {
        if (skillSpecies(player) == null) return;
        var data = player.getPersistentData();
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putInt(UNLOCK, Math.clamp(level, 0, 1));
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    static void migrateUnlock(ServerPlayer player, CompoundTag savedMagic) {
        if (skillSpecies(player) == null || migrated(player)) return;
        // This card existed only in the primordial tree before it became shared.
        var abilities = savedMagic.getCompound("abilities");
        var primordial = abilities.getCompound(PRIMORDIAL.location().toString()).getCompound(SKILL_KEY.location().toString());
        var maiden = abilities.getCompound(MAIDEN.location().toString()).getCompound(SKILL_KEY.location().toString());
        recordUnlock(player, primordial.contains("level", Tag.TAG_ANY_NUMERIC)
            ? primordial.getInt("level") : maiden.getInt("level"));
    }

    private static boolean migrated(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(UNLOCK, Tag.TAG_ANY_NUMERIC);
    }

    public static boolean restoreUnlock(ServerPlayer player) {
        if (skillSpecies(player) == null) return false;
        var magic = MagicData.getData(player);
        var skill = magic.getAbility(SKILL_KEY);
        if (skill == null) return false;
        if (!migrated(player)) migrateUnlock(player, magic.serializeNBT(player.registryAccess()));
        int level = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(UNLOCK);
        if (skill.level() == level) return false;
        skill.setLevel(level);
        return true;
    }

    static void ensureSkill(ServerPlayer player) {
        var speciesKey = skillSpecies(player);
        if (speciesKey == null) return;
        var magic = MagicData.getData(player);
        var abilities = magic.getAbilities();
        var registries = player.registryAccess();
        if (abilities.containsKey(SKILL_KEY) && !abilities.containsKey(LEGACY_KEY)) {
            if (restoreUnlock(player)) PacketDistributor.sendToPlayer(player, new SyncMagicData(magic.serializeNBT(registries)));
            return;
        }
        // Read old purchases before adding the missing card or rebuilding an empty tree.
        if (!migrated(player)) migrateUnlock(player, magic.serializeNBT(registries));
        var species = registries.registryOrThrow(DragonSpecies.REGISTRY).getHolder(speciesKey).orElse(null);
        var newSkill = registries.registryOrThrow(DragonAbility.REGISTRY).getHolder(SKILL_KEY).orElse(null);
        if (species == null || newSkill == null || !species.value().abilities().contains(newSkill)) return;
        boolean changed = magic.dataForSpeciesIsEmpty(speciesKey);
        if (changed) {
            // Fresh forms normally initialize through Dragon Survival. Existing empty data may need the same initialization.
            magic.refresh(player, species);
        }
        changed |= magic.addAbility(player, newSkill);
        changed |= restoreUnlock(player);
        var oldSkill = magic.getAbility(LEGACY_KEY);
        if (oldSkill != null && species.value().abilities().stream().noneMatch(holder -> holder.is(LEGACY_KEY))) {
            var data = player.getPersistentData();
            var persisted = data.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            persisted.put("mz_finance_legacy_lance", oldSkill.save(registries));
            data.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, persisted);
            changed |= magic.removeAbility(player, LEGACY_KEY);
        }
        if (changed) PacketDistributor.sendToPlayer(player, new SyncMagicData(magic.serializeNBT(registries)));
    }

    private static net.minecraft.nbt.CompoundTag cooldowns(ServerPlayer player) {
        return player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .getCompound(COOLDOWNS);
    }

    private static void saveCooldowns(ServerPlayer player, net.minecraft.nbt.CompoundTag slots) {
        var data = player.getPersistentData();
        var persisted = data.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        persisted.put(COOLDOWNS, slots);
        data.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, persisted);
    }

    static boolean ready(ServerPlayer player, int slot) {
        long left = cooldowns(player).getLong(Integer.toString(slot)) - player.server.overworld().getGameTime();
        if (left <= 0) return true;
        player.displayClientMessage(Component.translatable("malzeno.finance.throw_cooldown",
            slot + 1, (left + 19) / 20), true);
        return false;
    }

    static long startCooldown(ServerPlayer player, int slot) {
        long end = player.server.overworld().getGameTime() + 200;
        var slots = cooldowns(player);
        slots.putLong(Integer.toString(slot), end);
        saveCooldowns(player, slots);
        return end;
    }

    static void shortenCooldowns(ServerPlayer player, int ticks) {
        long now = player.server.overworld().getGameTime();
        var slots = cooldowns(player);
        if (slots.isEmpty()) return;
        for (String key : slots.getAllKeys()) slots.putLong(key, Math.max(now, slots.getLong(key) - ticks));
        saveCooldowns(player, slots);
    }

    static void snapshot(Snowball ball, ServerPlayer player, int slot, long cooldownEnd) {
        var data = ball.getPersistentData();
        data.putUUID(OWNER, player.getUUID());
        data.putInt(SLOT, slot);
        data.putLong(UNTIL, cooldownEnd);
    }

    static boolean isQualifiedThrow(Snowball ball) {
        return ball.getPersistentData().hasUUID(OWNER);
    }

    record ThrowHit(boolean landed, boolean effective) {}

    private static final class DamageReceipt {
        final LivingEntity target;
        final DamageSource source;
        boolean effective;

        DamageReceipt(LivingEntity target, DamageSource source) {
            this.target = target;
            this.source = source;
        }
    }

    static ThrowHit hurt(Snowball ball, LivingEntity target, DamageSource source, float amount) {
        if (!isQualifiedThrow(ball)) return new ThrowHit(target.hurt(source, amount), false);
        float health = target.getHealth();
        float absorption = target.getAbsorptionAmount();
        DamageReceipt parent = CURRENT_THROW.get();
        var receipt = new DamageReceipt(target, source);
        CURRENT_THROW.set(receipt);
        try {
            boolean landed = target.hurt(source, amount);
            // Training dummies can record positive final damage without lowering their stored health.
            boolean effective = landed && (receipt.effective || target.getHealth() < health
                || target.getAbsorptionAmount() < absorption);
            return new ThrowHit(landed, effective);
        } finally {
            if (parent == null) CURRENT_THROW.remove();
            else CURRENT_THROW.set(parent);
        }
    }

    static void recordDamage(LivingDamageEvent.Post event) {
        var receipt = CURRENT_THROW.get();
        if (receipt != null && receipt.target == event.getEntity() && receipt.source == event.getSource()
                && (event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) {
            receipt.effective = true;
        }
    }

    static boolean claimEffect(Snowball ball, ServerPlayer player) {
        var data = ball.getPersistentData();
        if (!data.hasUUID(OWNER) || data.getBoolean("mz_finance_throw_claimed") || !enabled(player)) return false;
        UUID owner = data.getUUID(OWNER);
        if (!owner.equals(player.getUUID()) || player.level() != ball.level() || !player.isAlive()) return false;
        data.putBoolean("mz_finance_throw_claimed", true);
        return true;
    }

    static void rebate(Snowball ball, ServerPlayer player, int ticks) {
        var data = ball.getPersistentData();
        var slots = cooldowns(player);
        String key = Integer.toString(data.getInt(SLOT));
        long end = slots.getLong(key);
        if (end != data.getLong(UNTIL)) return;
        slots.putLong(key, Math.max(player.server.overworld().getGameTime(), end - ticks));
        saveCooldowns(player, slots);
    }
}
