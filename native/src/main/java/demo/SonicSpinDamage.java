package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 旋冲直接命中期间的一次性标记，用于伤害 +25%。 */
public final class SonicSpinDamage {
    private static Player attacker;
    private static Entity target;

    public static boolean isPrimordial(Player p) {
        try {
            return DragonStateProvider.getData(p).speciesId().toString().equals("malzeno:primordial");
        } catch (Throwable ignored) { return false; }
    }

    public static void begin(Player p, Entity t) { attacker = p; target = t; }

    public static void end() { attacker = null; target = null; }

    static boolean matches(Entity hurt, Entity source) {
        return hurt == target && source == attacker;
    }
}
