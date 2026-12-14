package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbility;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

public final class BeloongUtilityAbilities {
    private static final Set<ResourceKey<DragonAbility>> NATIVE = Set.of(
        key("dragonsurvival:become_bigger"), key("dragonsurvival:become_smaller"));
    private static final ResourceKey<DragonAbility> AIR_STRIKE = key("beloong:air_strike");
    private static final String PENDING_AIR_STRIKE = "mz_pending_air_strike";

    private BeloongUtilityAbilities() {}

    private static ResourceKey<DragonAbility> key(String id) {
        return ResourceKey.create(DragonAbility.REGISTRY, ResourceLocation.parse(id));
    }

    public static boolean isNativeUtility(Player player, Holder<DragonAbility> ability) {
        return FormIds.PRIMORDIAL.equals(Malzeno.species(player))
            && ability.unwrapKey().filter(NATIVE::contains).isPresent();
    }

    public static boolean isQuestAbility(Player player, Holder<DragonAbility> ability) {
        return FormIds.PRIMORDIAL.equals(FormIds.species(player)) && ability.is(AIR_STRIKE);
    }

    public static boolean deferQuestAbility(ServerPlayer player, Holder<DragonAbility> ability) {
        if (!ability.is(AIR_STRIKE) || !FormIds.isMaiden(player)) return false;
        player.getPersistentData().putBoolean(PENDING_AIR_STRIKE, true);
        return true;
    }

    static boolean addCards(ServerPlayer player) {
        if (!FormIds.PRIMORDIAL.equals(Malzeno.species(player))) return false;
        MagicData data = MagicData.getData(player);
        boolean changed = false;
        if (player.getPersistentData().getBoolean(PENDING_AIR_STRIKE)) {
            var registry = player.registryAccess().registryOrThrow(DragonAbility.REGISTRY);
            if (data.getAbility(AIR_STRIKE) == null) {
                changed = registry.getHolder(AIR_STRIKE).map(ability -> data.addAbility(player, ability)).orElse(false);
            }
            if (data.getAbility(AIR_STRIKE) != null) player.getPersistentData().remove(PENDING_AIR_STRIKE);
        }
        for (var ability : NATIVE) changed |= addCard(player, data, ability);
        return changed;
    }

    static void restoreQuestAbility(ServerPlayer player, MagicData data, CompoundTag previousAbilities) {
        if (!FormIds.PRIMORDIAL.equals(FormIds.species(player))) return;
        var previous = previousAbilities.getCompound(AIR_STRIKE.location().toString());
        if (!previous.contains("level", Tag.TAG_ANY_NUMERIC)) return;
        var registry = player.registryAccess().registryOrThrow(DragonAbility.REGISTRY);
        registry.getHolder(AIR_STRIKE).ifPresent(ability -> {
            data.addAbility(player, ability);
            var restored = data.getAbility(AIR_STRIKE);
            if (restored != null) restored.setLevel(Math.clamp(previous.getInt("level"), 0, restored.getMaxLevel()));
        });
    }

    private static boolean addCard(ServerPlayer player, MagicData data, ResourceKey<DragonAbility> key) {
        if (data.getAbility(key) != null) return false;
        var registry = player.registryAccess().registryOrThrow(DragonAbility.REGISTRY);
        var skills = DragonStateProvider.getData(player).species().value().abilities();
        return registry.getHolder(key).filter(skills::contains)
            .map(ability -> data.addAbility(player, ability)).orElse(false);
    }
}
