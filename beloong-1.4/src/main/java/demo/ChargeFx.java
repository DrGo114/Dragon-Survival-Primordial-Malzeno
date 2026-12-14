package demo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** 龙娘蓄力招式的视觉特效发射器。所有实体只做客户端渲染，不参与伤害。 */
final class ChargeFx {
    private ChargeFx() {}

    static CbVfx burst(ServerPlayer p, Vec3 pos, float scale, int life) {
        return CbVfx.spawn(p, pos.x, pos.y, pos.z, CbVfx.AIRBURST, 0, life, scale);
    }

    static CbVfx groundRing(ServerPlayer p, Vec3 pos, float scale, int life) {
        return CbVfx.spawn(p, pos.x, pos.y + 0.02, pos.z, CbVfx.GROUND_RING, 0, life, scale);
    }

    static CbVfx owned(ServerPlayer p, int kind, int life, float scale, float yOff) {
        return CbVfx.spawnOwned(p.serverLevel(), p, kind, life, scale, yOff);
    }

    static void speedlines(ServerPlayer p, Vec3 pos, Vec3 dir, int count) {
        for (int i = 0; i < count; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            double r = 0.25 + p.getRandom().nextDouble() * 0.35;
            Vec3 at = pos.add(Math.cos(a) * r, (p.getRandom().nextDouble() - 0.5) * 0.8, Math.sin(a) * r);
            CbVfx e = CbVfx.spawn(p, at.x, at.y, at.z, CbVfx.SPEEDLINE, 0, 5,
                    0.5f + p.getRandom().nextFloat() * 0.5f);
            e.setDeltaMovement(dir.scale(0.10));
            e.setYRot((float) (Math.atan2(dir.x, dir.z) * 180.0 / Math.PI));
        }
    }
}
