package demo;

import by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbility;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

final class ArcbladeCycle {
    private static final ResourceKey<DragonAbility> ABILITY = ResourceKey.create(
        DragonAbility.REGISTRY, ResourceLocation.fromNamespaceAndPath("malzeno", "arcblade_cycle"));
    private static final String CHAIN = "mz_arc_chain";
    private static final String THROWN_MULTIPLIER = "mz_arc_throw_multiplier";
    private static final int MAX_STACKS = 4;

    private ArcbladeCycle() {}

    static void tick(ServerPlayer player) {
        if (player.tickCount % 10 != 0) return;
        if (addCard(player) | ensureFlow(player)) {
            var magic = MagicData.getData(player);
            PacketDistributor.sendToPlayer(player, new SyncMagicData(magic.serializeNBT(player.registryAccess())));
        }
        var state = Malzeno.states.get(player);
        if (state != null && state.superArcStacks >= 0) {
            showStacks(player, state.superArcStacks);
            return;
        }
        var chain = player.getPersistentData().getCompound(CHAIN);
        if (!chain.isEmpty() && (!chain.getString("species").equals(Malzeno.species(player)) || !isLearned(player))) {
            reset(player);
            return;
        }
        showStacks(player, chain.getInt("stacks"));
    }

    static boolean addCard(ServerPlayer player) { return addCard(player,ABILITY); }

    static boolean ensureFlow(ServerPlayer player) {
        return addCard(player,ResourceKey.create(DragonAbility.REGISTRY,ResourceLocation.parse("malzeno:form_and_flow")));
    }

    private static boolean addCard(ServerPlayer player, ResourceKey<DragonAbility> abilityKey) {
        String id = Malzeno.species(player);
        if (!supported(id)) return false;
        var magic = MagicData.getData(player);
        if (magic.getAbility(abilityKey) != null) return false;
        var registries = player.registryAccess();
        var species = registries.registryOrThrow(DragonSpecies.REGISTRY).getHolder(
            ResourceKey.create(DragonSpecies.REGISTRY, ResourceLocation.parse(id))).orElse(null);
        var ability = registries.registryOrThrow(DragonAbility.REGISTRY).getHolder(abilityKey).orElse(null);
        return species != null && ability != null && species.value().abilities().contains(ability)
            && magic.addAbility(player, ability);
    }

    private static boolean supported(String species) {
        return species.equals("malzeno:primordial") || species.equals("malzeno:maiden");
    }

    private static boolean isLearned(ServerPlayer player) {
        var ability = MagicData.getData(player).getAbility(ABILITY);
        return ability != null && ability.level() > 0 && !ability.isDisabled(false);
    }

    static float use(ServerPlayer player, String action) {
        String skill = Zanshin.BRANCHES.contains(action) && Zanshin.learned(player) ? action : skillId(action);
        if (skill.isEmpty()) return 1f;
        var state = Malzeno.states.get(player);
        if (state != null && state.superArcStacks >= 0) return 1f;
        String species = Malzeno.species(player);
        if (!supported(species) || !isLearned(player)) {
            reset(player);
            return 1f;
        }

        var data = player.getPersistentData();
        var chain = data.getCompound(CHAIN);
        if (!species.equals(chain.getString("species"))) {
            chain = new CompoundTag();
            chain.putString("species", species);
        }
        String previous = chain.getString("last_skill");
        int stacks = FlowTiming.stacks(Zanshin.learned(player),previous,skill,chain.getInt("stacks"));
        chain.putString("last_skill", skill);
        chain.putInt("stacks", stacks);
        data.put(CHAIN, chain);
        showStacks(player, stacks);
        return damageMultiplier(stacks);
    }

    static float damageMultiplier(int stacks) {
        return 1f + Math.max(0, stacks) * .25f;
    }

    static boolean piercesArmor(float castMultiplier) {
        return castMultiplier >= damageMultiplier(3);
    }

    static int currentStacks(ServerPlayer player) {
        var chain = player.getPersistentData().getCompound(CHAIN);
        return chain.getString("species").equals(Malzeno.species(player)) && isLearned(player)
            ? Math.clamp(chain.getInt("stacks"), 0, MAX_STACKS) : 0;
    }

    static float superMultiplier(int stacks) {
        return stacks == MAX_STACKS ? 2f : 1f;
    }

    static void finishSuper(ServerPlayer player, Malzeno.State state) {
        if (state.superArcStacks < 0) return;
        state.superArcStacks = -1;
        reset(player);
    }

    static String skillId(String action) {
        return switch (action) {
            case "heart_stab", "hagun_slash" -> "blade";
            case "ruin_burst", "ripper_lance" -> "shield";
            case "hidden_28k", "hidden_cross", "hidden_stomp", "hidden_drill", "flash_strike", "power_release", "throw",
                 "moonlight_sonata", "sunset_slash", "mirror_stance" -> action;
            default -> "";
        };
    }

    static int nextStacks(String previous, String skill, int stacks) {
        return FlowTiming.stacks(false,previous,skill,stacks);
    }

    static void reset(ServerPlayer player) {
        player.getPersistentData().remove(CHAIN);
        showStacks(player, 0);
    }

    private static void showStacks(ServerPlayer player, int stacks) {
        var current = player.getEffect(Assets.ARC_BLADE);
        if (current != null && stacks > 0 && current.isInfiniteDuration() && current.getAmplifier() == stacks - 1) return;
        if (current != null) player.removeEffect(Assets.ARC_BLADE);
        if (stacks > 0) {
            player.addEffect(new MobEffectInstance(Assets.ARC_BLADE,
                MobEffectInstance.INFINITE_DURATION, stacks - 1, false, false, true));
        }
    }

    static void captureThrow(Entity thrown, float multiplier) {
        if (multiplier > 1f) thrown.getPersistentData().putFloat(THROWN_MULTIPLIER, multiplier);
        else thrown.getPersistentData().remove(THROWN_MULTIPLIER);
    }

    static float thrownMultiplier(Entity thrown) {
        return Math.max(1f, thrown.getPersistentData().getFloat(THROWN_MULTIPLIER));
    }
}
