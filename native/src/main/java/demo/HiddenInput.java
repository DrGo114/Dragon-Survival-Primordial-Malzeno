package demo;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.minecraft.world.phys.Vec3;

/** 隐藏必杀首版输入：方向保持 10 tick，松开后 4 tick 内接跳跃/双键。 */
@EventBusSubscriber(modid = "malzeno", value = Dist.CLIENT)
public final class HiddenInput {
    private static int downTicks;
    private static int downCharge;
    private static long downRelease = -100;
    private static int backTicks;
    private static int backCharge;
    private static long backRelease = -100;
    private static boolean prevJump;
    private static boolean prevDown;
    private static long lastSneakTap = -100;
    private static boolean prevAttack;
    private static boolean prevUse;
    private static long suppressUntil;
    private static boolean airLock;
    private static boolean stompMode;
    private static boolean steerUntilLanding;
    private static int stompStart;

    private static String activeForm = "";
    private static final SuperMotion motion=new SuperMotion();
    private static int pendingSneak=-1;

    static boolean direction(Minecraft mc,com.mojang.blaze3d.platform.InputConstants.Key key){
        if(mc.player==null || mc.screen!=null || !mc.isWindowActive() || !mc.player.isAlive()
                || mc.player.isSpectator() || !FormIds.PRIMORDIAL.equals(FormIds.species(mc.player))
                || BranchInput.shieldFire(mc)) return false;
        var o=mc.options;
        int k=key.equals(o.keyShift.getKey())?2:key.equals(o.keyUp.getKey())?6:
                key.equals(o.keyDown.getKey())?4:key.equals(o.keyUse.getKey())?1:0;
        if(k==0)return false;
        int t=mc.player.tickCount;
        boolean reserve=k==SuperMotion.USE && motion.prefix(t);
        int side=motion.press(k,t);
        if(side!=0){
            send(mc,side==SuperMotion.FORWARD?"tide":"misogi");
            suppressUntil=t+2;
            pendingSneak=-1;
            lastSneakTap=-100;
        }
        return reserve;
    }

    private HiddenInput() {}

    private static boolean owns(Minecraft mc) {
        return FormIds.owns(mc.player);
    }

    private static void send(Minecraft mc, String action) {
        if (mc.player != null) HiddenAction.send(action);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        String form = FormIds.species(mc.player);
        if (!activeForm.equals(form)) {
            reset();
            activeForm = form;
        }
        if (!FormIds.owns(form) || BranchInput.shieldFire(mc) || mc.screen != null || !mc.player.isAlive() || mc.player.isSpectator()) {
            reset();
            return;
        }
        int tick = mc.player.tickCount;
        boolean down = mc.options.keyShift.isDown();
        boolean back = mc.options.keyDown.isDown();
        boolean forward = mc.options.keyUp.isDown();
        boolean jump = mc.options.keyJump.isDown();
        boolean attack = mc.options.keyAttack.isDown();
        boolean use = mc.options.keyUse.isDown();
        boolean maiden = FormIds.MAIDEN.equals(form);
        if (mc.player.onGround()) {
            airLock = false;
            stompMode = false;
            steerUntilLanding = false;
        }

        if (down) {
            downTicks++;
        } else if (downTicks > 0) {
            downCharge = Math.min(downTicks, 10);
            downRelease = tick;
            downTicks = 0;
        }
        if (back) {
            backTicks++;
        } else if (backTicks > 0) {
            backCharge = Math.min(backTicks, 10);
            backRelease = tick;
            backTicks = 0;
        }

        boolean jumpEdge = jump && !prevJump;
        boolean sneakPressed = down && !prevDown;
        boolean doubleSneak = false;
        if (sneakPressed) {
            if (!mc.player.onGround() && tick - lastSneakTap <= 6) {
                doubleSneak = true;
                lastSneakTap = -100;
                downTicks = 0;
            } else {
                lastSneakTap = tick;
            }
        }
        boolean downReady = downTicks >= 10 || (downCharge >= 10 && tick - downRelease <= 4);
        if (jumpEdge && downReady) {
            send(mc, "jump");
            // 客户端先写一次起跳冲量，避免同 tick 原版 jumpFromGround 覆盖。
            double boost = 1.425;
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x,
                    Math.max(mc.player.getDeltaMovement().y, boost), mc.player.getDeltaMovement().z);
            steerUntilLanding = true;
            downTicks = 0;
            downCharge = 0;
            downRelease = -100;
        }
        if(!maiden && doubleSneak && motion.prefix(tick)){
            pendingSneak=tick;
            doubleSneak=false;
        }
        if(pendingSneak>=0 && !motion.prefix(tick)){
            doubleSneak=!mc.player.onGround() && tick-pendingSneak<=7;
            pendingSneak=-1;
        }
        if (doubleSneak) {
            send(mc, "chord");
            if (maiden) {
                airLock = true;
                stompMode = true;
                stompStart = tick;
            }
        }
        boolean chord = attack && use && (!prevAttack || !prevUse);
        if (chord) {
            // 电钻保持原操作：后蓄力 + 前 + 左右键。
            if (forward && backCharge >= 10 && tick - backRelease <= 4) {
                send(mc, "drill");
                suppressUntil = tick + 2;
            }
        }

        prevJump = jump;
        prevDown = down;
        prevAttack = attack;
        prevUse = use;
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!owns(mc) || !activeForm.equals(FormIds.species(mc.player)) || !mc.player.isAlive()
                || mc.player.isSpectator() || mc.screen != null) {
            reset();
            return;
        }
        var input = event.getInput();
        if(mc.player.tickCount<HiddenLocal.superUntil && FormIds.PRIMORDIAL.equals(activeForm)){
            input.forwardImpulse=input.leftImpulse=0;
            input.jumping=false;
            mc.player.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (airLock) {
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.jumping = false;
            if (stompMode && HiddenLocal.stomp && !mc.player.onGround()) {
                int age = (mc.player.tickCount - stompStart)*(HiddenLocal.fast?5:4)/4;
                double y = age < 6 ? 0.08 : -Math.min(3.20, 0.20 + 0.50 * (age - 5));
                // 客户端也清横向惯性，避免只靠服务端纠偏。
                mc.player.setDeltaMovement(0, y, 0);
            }
            return;
        }
        if (steerUntilLanding && !mc.player.onGround()) {
            Vec3 forward = new Vec3(mc.player.getLookAngle().x, 0, mc.player.getLookAngle().z).normalize();
            if (forward.lengthSqr() < 1e-6) forward = new Vec3(0, 0, 1);
            Vec3 left = new Vec3(forward.z, 0, -forward.x);
            Vec3 wish = forward.scale(input.forwardImpulse).add(left.scale(input.leftImpulse));
            if (wish.lengthSqr() > 1e-5) {
                Vec3 v = mc.player.getDeltaMovement();
                Vec3 xz = new Vec3(v.x, 0, v.z).lerp(wish.normalize().scale(0.45), 0.25);
                mc.player.setDeltaMovement(xz.x, v.y, xz.z);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !owns(mc) || BranchInput.shieldFire(mc)) return;
        if (event.isAttack() || event.isUseItem()) {
            if (mc.player.tickCount <= suppressUntil) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static void reset() {
        motion.clear(); pendingSneak=-1; HiddenLocal.superUntil=0;
        HiddenLocal.stomp = false;
        downTicks = 0;
        backTicks = 0;
        downCharge = 0;
        backCharge = 0;
        downRelease = backRelease = -100;
        prevJump = prevAttack = prevUse = false;
        prevDown = false;
        lastSneakTap = -100;
        suppressUntil = 0;
        airLock = false;
        stompMode = false;
        steerUntilLanding = false;
        stompStart = 0;
    }
}
