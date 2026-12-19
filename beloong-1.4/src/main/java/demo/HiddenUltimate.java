package demo;

import by.dragonsurvivalteam.dragonsurvival.common.codecs.ability.animation.AnimationType;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 隐藏必杀：首版服务端动作链，输入由 HiddenInput 通过 HiddenAction 数据包提交。 */
final class HiddenUltimate {
    private static final Map<UUID, State> STATES = new HashMap<>();

    private HiddenUltimate() {}

    private static final class State {
        String species;
        String phase = "";
        long start;
        long end;
        long followupEnd;
        long castId;
        boolean riseHit;
        boolean riseFx;
        boolean stompHit;
        boolean pendingDrill;
        boolean stompUsed;
        boolean airJumped;
        boolean jumpUsed;
        boolean sawAir;
        boolean wingOpened;
        boolean crossQueued;
        long riseAt;
        Vec3 riseOrigin = Vec3.ZERO;
        boolean fxRiseStarted;
        int fxRiseTicks;
        boolean fxStompBurst;
        boolean fxSecond;
        boolean fxLanding;
        int fxDrillTicks;
        CbVfx diveFx;
        CbVfx noseFx;
        CbVfx helixFx;
        Vec3 dir = Vec3.ZERO;
        double remaining;
        final Set<UUID> hits = new HashSet<>();
        final List<Pending> pending = new ArrayList<>();
    }

    private record Pending(UUID target, long due, float damage) {}

    private static State state(ServerPlayer p) {
        String species = FormIds.species(p);
        State previous = STATES.get(p.getUUID());
        if (previous != null && !species.equals(previous.species)) reset(p);
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        s.species = species;
        return s;
    }

    static boolean locked(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && !s.phase.isEmpty() && FormIds.species(p).equals(s.species);
    }

    /** 客户端只发 jump；由服务端根据本轮是否已起跳决定首次升空还是二段跳。 */
    static void jump(ServerPlayer p) {
        if (!FormIds.owns(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        if (!s.jumpUsed) {
            rise(p);
        } else if (FormIds.isMaiden(p) && !s.airJumped) {
            airJump(p);
        }
    }

    static void rise(ServerPlayer p) {
        if (!FormIds.owns(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        if (locked(p) || !FormIds.owns(p) || s.jumpUsed) return;
        boolean maiden = FormIds.isMaiden(p);
        s.jumpUsed = true;
        s.sawAir = false;
        s.wingOpened = false;
        s.crossQueued = false;
        s.riseAt = p.level().getGameTime();
        if(Diag.enabled()) Diag.log("[MZHIDDEN] rise species=" + FormIds.species(p) + " y=" + p.getY()
                + " vy=" + p.getDeltaMovement().y);
        s.phase = "RISE";
        s.start = p.level().getGameTime();
        s.end = s.start + (maiden ? 10 : 14);
        s.castId = s.start;
        s.riseHit = false;
        s.riseFx = false;
        s.stompUsed = false;
        s.airJumped = false;
        s.hits.clear();
        if (maiden) Malzeno.sound(p, "maiden_28k");
        Malzeno.anim(p, maiden ? "skill0_28K" : "Skill0_28K");
        Malzeno.push(p, new Vec3(0, 1.0, 0));
    }

    static void chord(ServerPlayer p) {
        if (!FormIds.owns(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        long now = p.level().getGameTime();
        if (FormIds.isMaiden(p)) {
            // 龙娘大跳只靠蹲+空格；空中任意时刻可双键踩头，不需要先蓄力。
            if (!s.stompUsed && !p.onGround()
                    && (s.phase.equals("FREE") || s.phase.equals("FALL") || s.phase.equals("RISE"))) {
                s.stompUsed = true;
                s.phase = "STOMP";
                s.start = now;
                s.end = now + 9;
                s.castId = now;
                s.stompHit = false;
                s.hits.clear();
                HiddenState.send(p, true);
                Malzeno.anim(p, "skill0_2KK");
                Malzeno.push(p, new Vec3(0, -0.2, 0));
            }
            return;
        }
        if (s.phase.equals("RISE")) {
            s.crossQueued = true;
            return;
        }
        if (s.phase.equals("FOLLOW") && now < s.followupEnd && !p.onGround()) {
            enterCross(p, s, now);
        }
    }

    static void airJump(ServerPlayer p) {
        if (!FormIds.owns(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        if (s.airJumped || p.onGround() || !FormIds.isMaiden(p)) return;
        if (!s.phase.equals("RISE") && !s.phase.equals("FREE") && !s.phase.equals("FALL")) return;
        s.airJumped = true;
        if(Diag.enabled()) Diag.log("[MZHIDDEN] airjump y=" + p.getY());
        Vec3 look = p.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0, look.z).normalize();
        if (horizontal.lengthSqr() < 1e-6) horizontal = new Vec3(0, 0, 1);
        // 二段跳按当前视角强制改向，不再保留上一段惯性。
        Malzeno.push(p, new Vec3(horizontal.x * 1.15, 1.05, horizontal.z * 1.15));
        Malzeno.anim(p, "skill0_28K");
    }

    static void drill(ServerPlayer p) {
        if (!FormIds.owns(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        if (!FormIds.isMaiden(p)) return;
        if (s.phase.equals("LAND")) {
            s.pendingDrill = true;
            return;
        }
        if (!s.phase.isEmpty() && !s.phase.equals("FREE")) return;
        if(Diag.enabled()) Diag.log("[MZHIDDEN] drill y=" + p.getY());
        s.phase = "DRILL";
        s.start = p.level().getGameTime();
        s.end = s.start + 15;
        s.castId = s.start;
        s.dir = p.getLookAngle().normalize();
        s.remaining = 12.0;
        s.hits.clear();
        Malzeno.sound(p, "maiden_46p");
        p.teleportTo(p.getX(), p.getY() + 0.5, p.getZ());
        Malzeno.beginSkillHover(p);
        Malzeno.grantInvuln(p, 2);
        Malzeno.anim(p, "skill0_46P");
        ChargeFx.burst(p, p.position().add(0, 1.0, 0), 1.8f, 5);
        s.noseFx = ChargeFx.owned(p, CbVfx.NOSE_CONE, 15, 1.2f, 1.2f);
        s.helixFx = ChargeFx.owned(p, CbVfx.HELIX, 15, 1.0f, 1.0f);
        s.fxDrillTicks = 15;
        Malzeno.push(p, s.dir.scale(2.1));
    }

    static void reset(ServerPlayer p) {
        State s = STATES.remove(p.getUUID());
        if (s == null) return;
        s.phase = "";
        s.pendingDrill = false;
        s.pending.clear();
        s.jumpUsed = false;
        s.stompUsed = false;
        s.airJumped = false;
        s.crossQueued = false;
        if (s.diveFx != null) { s.diveFx.discard(); s.diveFx = null; }
        endDrillFx(s);
        HiddenState.send(p, false);
        Malzeno.restoreSkillGravity(p);
    }

    static void tick(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long now = p.level().getGameTime();
        if (!p.isAlive() || p.isSpectator() || !s.species.equals(FormIds.species(p))) { reset(p); return; }
        // 电钻结束后仍要结算延迟 0.3 秒的印记引爆。
        processPending(p, s, now);
        if (s.jumpUsed) {
            if (!p.onGround()) s.sawAir = true;
            if (p.onGround() && (s.sawAir || now - s.riseAt >= 4)) {
                s.jumpUsed = false;
                s.airJumped = false;
                s.stompUsed = false;
                s.sawAir = false;
                if (s.phase.equals("RISE") || s.phase.equals("FOLLOW") || s.phase.equals("FREE")) {
                    s.phase = "";
                    Malzeno.restoreSkillGravity(p);
                }
            }
        }
        if (s.phase.isEmpty()) return;
        switch (s.phase) {
            case "RISE" -> {
                if (!s.fxRiseStarted && !p.onGround()) {
                    s.fxRiseStarted = true;
                    s.fxRiseTicks = 4;
                    ChargeFx.burst(p, s.riseOrigin, 2.2f, 5);
                }
                if (s.fxRiseTicks > 0) {
                    ChargeFx.speedlines(p, p.position(), p.getDeltaMovement().scale(-1), 2);
                    s.fxRiseTicks--;
                }
                if (!FormIds.isMaiden(p) && now - s.start >= 5 && !s.riseFx) {
                    s.riseFx = true;
                    dragon28Fx(p, true);
                }
                if (!FormIds.isMaiden(p)) {
                    dragonRiseHit(p, s);
                }
                if (!FormIds.isMaiden(p) && !s.fxSecond && now - s.start >= 10) {
                    s.fxSecond = true;
                    dragon28Fx(p, false);
                }
                if (now >= s.end) {
                    if (FormIds.isMaiden(p)) {
                        s.phase = p.onGround() ? "LAND" : "FREE";
                        s.end = p.onGround() ? now + 7 : 0;
                    } else if (s.crossQueued) {
                        s.crossQueued = false;
                        enterCross(p, s, now);
                    } else {
                        openWings(p, s);
                        s.phase = "FOLLOW";
                        s.followupEnd = now + 20;
                        s.end = 0;
                    }
                }
            }
            case "FOLLOW" -> {
                if (now >= s.followupEnd) s.phase = "";
            }
            case "CROSS" -> {
                if (s.hits.isEmpty() && now - s.start == 6) {
                    dragonCrossHit(p, s);
                }
                if (now >= s.end) s.phase = "";
            }
            case "STOMP" -> {
                long age = now - s.start;
                // 前 6 tick 缓降；之后加速下落，但起手动画 skill0_2KK 保留 9 tick。
                double y = age < 6 ? 0.08 : -Math.min(3.2, 0.2 + 0.5 * (age - 5));
                p.setDeltaMovement(0, y, 0);
                maidenStompHit(p, s);
                if (age >= 6 && !s.fxStompBurst) {
                    s.fxStompBurst = true;
                    ChargeFx.burst(p, p.position(), 1.6f, 5);
                    s.diveFx = ChargeFx.owned(p, CbVfx.DIVE_CONE, 20, 1.1f, 0.1f);
                }
                if (s.fxStompBurst) ChargeFx.speedlines(p, p.position(), new Vec3(0, -1, 0), 2);
                if (p.onGround()) {
                    enterLand(p, s, now);
                } else if (age >= 9) {
                    s.phase = "FALL";
                    s.end = 0;
                    Malzeno.anim(p, "skill0_2KK_FallLoop", AnimationType.LOOPING);
                }
            }
            case "FREE" -> {
                if (p.onGround()) {
                    s.phase = "";
                    s.jumpUsed = false;
                    s.stompUsed = false;
                    s.airJumped = false;
                }
            }
            case "FALL" -> {
                if (p.onGround()) {
                    enterLand(p, s, now);
                } else {
                    maidenStompHit(p, s);
                    p.setDeltaMovement(0, -3.2, 0);
                }
            }
            case "LAND" -> {
                p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
                if (s.pendingDrill && now >= s.end) {
                    s.pendingDrill = false;
                    s.phase = "";
                    drill(p);
                    return;
                }
                if (now >= s.end) { s.phase = ""; s.jumpUsed = false; s.stompUsed = false; s.airJumped = false; }
            }
            case "DRILL" -> tickDrill(p, s, now);
            default -> s.phase = "";
        }
    }

    private static void endDrillFx(State s) {
        if (s.noseFx != null) { s.noseFx.discard(); s.noseFx = null; }
        if (s.helixFx != null) { s.helixFx.discard(); s.helixFx = null; }
        s.fxDrillTicks = 0;
    }

    /** 28K 两段刀光：第一下抄贯心刺第二下并转 90°，第二下抄贯心刺第一下的 ±45°。 */
    private static void dragon28Fx(ServerPlayer p, boolean first) {
        String form = Malzeno.state(p).form.replace("blood_erosion", "blooderosion");
        String tex = "mz_thrust_" + form;
        if (first) {
            BoneFx.send(p, tex, "wing_left_lower_bones", 90f);
        } else {
            BoneFx.send(p, tex, "wing_left_lower_bones", 45f);
            BoneFx.send(p, tex, "wing_left_lower_bones", -45f);
        }
    }

    private static void openWings(ServerPlayer p, State s) {
        if (FormIds.isMaiden(p) || s.wingOpened) return;
        s.wingOpened = true;
        try {
            var flight = by.dragonsurvivalteam.dragonsurvival.registry.attachments.FlightData.getData(p);
            if (!flight.areWingsSpread) {
                flight.areWingsSpread = true;
                flight.sync(p);
            }
        } catch (Throwable ignored) {}
    }

    private static void enterCross(ServerPlayer p, State s, long now) {
        // 派生十字斩时收翼、停止飞行，并给一个向下的冲力。
        try {
            var flight = by.dragonsurvivalteam.dragonsurvival.registry.attachments.FlightData.getData(p);
            if (flight.areWingsSpread || flight.hasFlight) {
                flight.areWingsSpread = false;
                flight.hasFlight = false;
                flight.sync(p);
            }
        } catch (Throwable ignored) {}
        s.phase = "CROSS";
        s.start = now;
        s.end = now + 42;
        s.castId = now;
        s.hits.clear();
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-6) flat = new Vec3(0, 0, 1);
        flat = flat.normalize();
        // 斜下方冲量：朝视线水平前方 + 向下，避免纯垂直砸地。
        Malzeno.push(p, new Vec3(flat.x * 0.9, -0.9, flat.z * 0.9));
        Vfx.cross(p, 10);
        Malzeno.anim(p, "Skill0_2KK");
    }

    private static void enterLand(ServerPlayer p, State s, long now) {
        s.phase = "LAND";
        s.end = now + 7;
        s.jumpUsed = false;
        s.sawAir = false;
        if (s.diveFx != null) {
            s.diveFx.discard();
            s.diveFx = null;
        }
        if (!s.fxLanding) {
            s.fxLanding = true;
            ChargeFx.groundRing(p, p.position(), 3.0f, 8);
        }
        if (FormIds.isMaiden(p)) Malzeno.sound(p, "air_crush");
        HiddenState.send(p, false);
        Malzeno.anim(p, "skill0_2KK_HitGround");
    }

    private static void dragonRiseHit(ServerPlayer p, State s) {
        double radius = Malzeno.breathRange(p) * 0.75;
        Vec3 center = p.getBoundingBox().getCenter();
        int found = 0;
        for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(radius + 1.0), x -> Combat.hostile(p, x))) {
            if (!Malzeno.sphereTouches(center, radius, target.getBoundingBox())) continue;
            found++;
            if (s.hits.add(target.getUUID())) {
                s.riseHit = true;
                Combat.dealResolved(p, target, DragonDamage.amount(p, "ruin_burst"), "hidden_28k", s.castId, 1f);
                String[] pool = {"hookslash", "hookslash1", "hookslash2", "wetslash1", "wetslash2", "wetslash3"};
                Malzeno.sound(p, pool[p.getRandom().nextInt(pool.length)]);
            }
        }
        if(Diag.enabled()) Diag.log("[MZHIDDEN] 28K sphere r=" + radius + " found=" + found + " hits=" + s.hits.size());
    }

    private static void dragonCrossHit(ServerPlayer p, State s) {
        float amount = 21f * 0.95f;
        Vec3 look = p.getLookAngle();
        Vec3 center = p.position().add(0, 2, 0).add(look.scale(4));
        for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(13), x -> Combat.hostile(p, x))) {
            if (s.hits.add(target.getUUID()) && target.getBoundingBox().getCenter().distanceTo(center) <= 10.0) {
                Combat.deal(p, target, amount, "hidden_cross", s.castId);
                String[] pool = {"hookslash", "hookslash1", "hookslash2", "wetslash1", "wetslash2", "wetslash3"};
                Malzeno.sound(p, pool[p.getRandom().nextInt(pool.length)]);
            }
        }
    }

    private static void maidenStompHit(ServerPlayer p, State s) {
        float amount = reference(p, "moonlight_sonata", true) * 0.5f;
        Vec3 center = p.position();
        AABB box = p.getBoundingBox().inflate(3.5, 3.0, 3.5);
        for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class,
                box, x -> Combat.hostile(p, x))) {
            if (center.distanceTo(target.getBoundingBox().getCenter()) <= 3.0 && s.hits.add(target.getUUID())) {
                Combat.dealResolved(p, target, amount, "hidden_stomp", s.castId, 1f);
            }
        }
    }

    private static void tickDrill(ServerPlayer p, State s, long now) {
        if (now >= s.end || s.remaining <= 0.05) {
            s.phase = "";
            endDrillFx(s);
            Malzeno.restoreSkillGravity(p);
            return;
        }
        Vec3 from = p.position();
        if (s.fxDrillTicks > 0) {
            ChargeFx.speedlines(p, p.position().add(0, 1.0, 0), s.dir.scale(-1), 2);
            s.fxDrillTicks--;
        }
        Malzeno.push(p, s.dir.scale(2.1));
        Vec3 to = p.position();
        s.remaining -= from.distanceTo(to);
        float damage = reference(p, "sunset_slash", false);
        AABB cube = new AABB(p.getX() - 1.5, p.getY() - 1.5, p.getZ() - 1.5,
                p.getX() + 1.5, p.getY() + 1.5, p.getZ() + 1.5);
        for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class,
                cube, x -> Combat.hostile(p, x))) {
            if (s.hits.add(target.getUUID())) {
                Combat.dealResolved(p, target, damage, "hidden_drill", s.castId, 1f);
                queueMarkBlast(p, s, target, now);
            }
        }
        if (p.horizontalCollision || p.verticalCollision) {
            s.phase = "";
            endDrillFx(s);
            Malzeno.restoreSkillGravity(p);
        }
    }

    private static void queueMarkBlast(ServerPlayer p, State s, LivingEntity target, long now) {
        boolean sun = target.hasEffect(Assets.SUN_MARK);
        boolean moon = target.hasEffect(Assets.MOON_MARK);
        if (!sun && !moon) return;
        long killer = target.getPersistentData().getLong("mz_mark_killer");
        if (killer != 0 && killer != p.getUUID().getMostSignificantBits()) return;
        s.pending.add(new Pending(target.getUUID(), now + 6, reference(p, "moonlight_sonata", true) * 0.5f));
    }

    private static void processPending(ServerPlayer p, State s, long now) {
        if (s.pending.isEmpty()) return;
        for (Iterator<Pending> it = s.pending.iterator(); it.hasNext(); ) {
            Pending pending = it.next();
            if (now < pending.due()) continue;
            if (p.serverLevel().getEntity(pending.target()) instanceof LivingEntity target && target.isAlive()) {
                target.removeEffect(Assets.SUN_MARK);
                target.removeEffect(Assets.MOON_MARK);
                Combat.syncMarks(target);
                Combat.dealResolved(p, target, pending.damage(), "hidden_mark_blast", s.castId, 1f);
                Vec3 push = target.position().subtract(p.position()).normalize().scale(0.65);
                target.setDeltaMovement(push.x, 0.55, push.z);
                target.hurtMarked = true;
                CbVfx.spawn(p, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                        target.getZ(), CbVfx.CROSS, 0, 10, 1.8f);
            }
            it.remove();
        }
    }

    private static float reference(ServerPlayer p, String skill, boolean charged) {
        try {
            JsonObject variant = Malzeno.variant(skill, "normal");
            return DragonDamage.referenceAmount(p, variant, charged);
        } catch (Throwable ignored) {
            return 8f;
        }
    }
}
