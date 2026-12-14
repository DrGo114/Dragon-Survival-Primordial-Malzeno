package demo;

import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Snowball;

public final class ArcbladeDamageSource extends DamageSource {
    private ArcbladeDamageSource(Holder<DamageType> type, Entity direct, Entity attacker) {
        super(type, direct, attacker);
    }

    static DamageSource create(Holder<DamageType> type, Entity direct, Entity attacker, float castMultiplier) {
        return ArcbladeCycle.piercesArmor(castMultiplier)
            ? new ArcbladeDamageSource(type, direct, attacker)
            : new DamageSource(type, direct, attacker);
    }

    public static float effectiveArmor(DamageSource source, float armor) {
        if (source instanceof ArcbladeDamageSource) return armor * .5f;
        Entity direct = source.getDirectEntity();
        if ((direct instanceof AbstractArrow || direct instanceof Snowball)
            && ArcbladeCycle.piercesArmor(ArcbladeCycle.thrownMultiplier(direct))) return armor * .5f;
        return armor;
    }
}
