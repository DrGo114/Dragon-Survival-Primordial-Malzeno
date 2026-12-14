package demo;

final class ArmsRules {
    static final int SUN_BASE = 10;
    static boolean bleeds(int misses, int roll) { return roll < 15 * (1 + Math.clamp(misses, 0, 4)); }
    static int nextBlock(int blocks) { return Math.clamp(blocks, 0, 9) + 1; }
    static float bonus(int blocks) { return Math.clamp(blocks, 0, 10) / 10f; }

    // Double the vanilla two durability per XP, shared across damaged equipment.
    static void repair(int[] damage, int xp) {
        long pool = 4L * xp;
        while (pool > 0) {
            int remaining = 0;
            for (int d : damage) if (d > 0) remaining++;
            if (remaining == 0) return;
            long share = Math.max(1, pool / remaining);
            for (int i = 0; i < damage.length && pool > 0; i++) {
                int used = (int)Math.min(damage[i], Math.min(pool, share));
                damage[i] -= used;
                pool -= used;
            }
        }
    }
}
