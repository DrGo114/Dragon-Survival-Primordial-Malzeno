package demo;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageType;
final class DamageTypesCB {
    static final ResourceKey<DamageType> BLOODBLIGHT=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("malzeno:bloodblight"));
    static final ResourceKey<DamageType> CHARGED=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("malzeno:charged_throw"));
    static final ResourceKey<DamageType> EXTINCTION_SONG=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("malzeno:extinction_song"));
    static final ResourceKey<DamageType> SKILL=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("malzeno","skill"));
    static final ResourceKey<DamageType> AIR_STRIKE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.parse("beloong:air_strike"));
}
