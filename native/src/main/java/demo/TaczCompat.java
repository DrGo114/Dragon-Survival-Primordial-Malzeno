package demo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;

/** TaCZ 可选联动：全部走反射，未安装时零依赖。 */
public final class TaczCompat {
    private static final ThreadLocal<Boolean> CHECKING_NATIVE_RELOAD = new ThreadLocal<>();
    private static Boolean present;
    private static Class<?> cIGun, cTimeless, cOperator, cReloadState;

    static boolean present() {
        if (present == null) {
            try {
                cIGun = Class.forName("com.tacz.guns.api.item.IGun");
                cTimeless = Class.forName("com.tacz.guns.api.TimelessAPI");
                cOperator = Class.forName("com.tacz.guns.api.entity.IGunOperator");
                cReloadState = Class.forName("com.tacz.guns.api.entity.ReloadState");
                present = true;
            } catch (Throwable t) {
                present = false;
            }
        }
        return present;
    }

    private static Object gun(ItemStack stack) {
        try {
            return cIGun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, stack);
        } catch (Throwable t) { return null; }
    }

    static boolean isGun(ItemStack stack) {
        return present() && cIGun.isInstance(stack.getItem());
    }

    static String gunId(ItemStack stack) {
        if (!present()) return null;
        Object g = gun(stack);
        if (g == null) return null;
        try {
            Object id = cIGun.getMethod("getGunId", ItemStack.class).invoke(g, stack);
            return id instanceof ResourceLocation rl ? rl.toString() : null;
        } catch (Throwable t) { return null; }
    }

    static String gunType(ItemStack stack) {
        String id = gunId(stack);
        if (id == null) return null;
        try {
            Object opt = cTimeless.getMethod("getCommonGunIndex", ResourceLocation.class)
                    .invoke(null, ResourceLocation.parse(id));
            if (!(opt instanceof java.util.Optional<?> o) || o.isEmpty()) return null;
            Object index = o.get();
            Object type = index.getClass().getMethod("getType").invoke(index);
            return type instanceof String s ? s : null;
        } catch (Throwable t) { return null; }
    }

    static boolean aiming(ServerPlayer p) {
        if (!present()) return false;
        try {
            Object op = cOperator.getMethod("fromLivingEntity", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
            return Boolean.TRUE.equals(cOperator.getMethod("getSynIsAiming").invoke(op));
        } catch (Throwable t) { return false; }
    }

    static boolean reloading(ServerPlayer p) {
        if (!present()) return false;
        try {
            Object op = cOperator.getMethod("fromLivingEntity", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
            Object state = cOperator.getMethod("getSynReloadState").invoke(op);
            if (state == null) return false;
            Object type = cReloadState.getMethod("getStateType").invoke(state);
            return type != null && !"NOT_RELOADING".equals(String.valueOf(type));
        } catch (Throwable t) { return false; }
    }

    private static Class<?> cAttachment;

    /** 每发子弹消耗的平衡值。 */
    static int balanceCost(String type) {
        return switch (type == null ? "" : type) {
            case "sniper", "dmr", "rpg" -> 5;
            case "shotgun" -> 3;
            case "rifle", "mg" -> 2;
            default -> 1; // pistol / smg
        };
    }

    private static int maxAmmo(ItemStack stack) {
        try {
            if (cAttachment == null) cAttachment = Class.forName("com.tacz.guns.util.AttachmentDataUtils");
            Object id = cIGun.getMethod("getGunId", ItemStack.class).invoke(cIGun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, stack), stack);
            Object opt = cTimeless.getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, id);
            if (!(opt instanceof java.util.Optional<?> o) || o.isEmpty()) return 0;
            Object data = o.get().getClass().getMethod("getGunData").invoke(o.get());
            Object max = cAttachment.getMethod("getAmmoCountWithAttachment", ItemStack.class, data.getClass())
                    .invoke(null, stack, data);
            return max instanceof Integer i ? i : 0;
        } catch (Throwable t) { return 0; }
    }

    private static int currentAmmo(ItemStack stack) {
        try {
            Object g = cIGun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, stack);
            if (g == null) return 0;
            Object n = cIGun.getMethod("getCurrentAmmoCount", ItemStack.class).invoke(g, stack);
            return n instanceof Integer i ? i : 0;
        } catch (Throwable t) { return 0; }
    }

    private static Object gunOperator(LivingEntity entity) throws ReflectiveOperationException {
        return cOperator.getMethod("fromLivingEntity", LivingEntity.class).invoke(null, entity);
    }

    private static boolean needsReserveAmmo(Player player) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(cOperator.getMethod("needCheckAmmo").invoke(gunOperator(player)));
    }

    /** Ask TaCZ to check its own inventory capability, ammo boxes and gun rules. */
    private static boolean nativeReloadAvailable(Player player, ItemStack stack) {
        CHECKING_NATIVE_RELOAD.set(true);
        try {
            if (!needsReserveAmmo(player)) return true;
            var item = stack.getItem();
            return Boolean.TRUE.equals(item.getClass().getMethod("canReload", LivingEntity.class, ItemStack.class)
                    .invoke(item, player, stack));
        } catch (ReflectiveOperationException | RuntimeException e) {
            // An unrecognized TaCZ API must never make a normal reload spend balance.
            return true;
        } finally {
            CHECKING_NATIVE_RELOAD.remove();
        }
    }

    /** Called by the mixin only if TaCZ has already rejected the normal reload. */
    public static boolean canAttemptBalanceReload(Player player, ItemStack stack) {
        if (CHECKING_NATIVE_RELOAD.get() != null || !present() || stack == null || stack.isEmpty()
                || !FinanceThrow.canBalanceReload(player) || !player.getMainHandItem().equals(stack)) return false;
        try {
            Object item = gun(stack);
            if (item == null || !needsReserveAmmo(player)) return false;
            if (Boolean.TRUE.equals(cIGun.getMethod("useInventoryAmmo", ItemStack.class).invoke(item, stack))) return false;
            return currentAmmo(stack) < maxAmmo(stack);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private record PendingReload(ItemStack gun, int bullets, int cost, long endTick) {}
    private static final java.util.Map<java.util.UUID, PendingReload> PENDING = new java.util.HashMap<>();

    static boolean hasPending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    private static int reloadTicks(ItemStack gun) {
        try {
            Object g = cIGun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, gun);
            Object id = cIGun.getMethod("getGunId", ItemStack.class).invoke(g, gun);
            Object opt = cTimeless.getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, id);
            if (opt instanceof java.util.Optional<?> o && o.isPresent()) {
                Object data = o.get().getClass().getMethod("getGunData").invoke(o.get());
                Object reload = data.getClass().getMethod("getReloadData").invoke(data);
                Object feed = reload.getClass().getMethod("getFeed").invoke(reload);
                String field = currentAmmo(gun) <= 0 ? "getEmptyTime" : "getTacticalTime";
                Object seconds = feed.getClass().getMethod(field).invoke(feed);
                float value = seconds instanceof Number n ? n.floatValue() : 2f;
                return Math.max(5, Math.round(value * 20));
            }
        } catch (Throwable ignored) {}
        return 40;
    }

    private static void playReloadAnimation(ServerPlayer player, ItemStack gun) {
        try {
            Class<?> packetClass = Class.forName("com.tacz.guns.network.message.event.ServerMessageGunReload");
            Object packet = packetClass.getConstructor(int.class, ItemStack.class)
                    .newInstance(player.getId(), gun.copy());
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    player, (net.minecraft.network.protocol.common.custom.CustomPacketPayload) packet);
        } catch (Throwable ignored) {}
    }

    /** 开始一次平衡值代偿换弹：先播动画，到点再补弹扣值。 */
    static boolean tryBalanceReload(ServerPlayer p, ItemStack gun) {
        if (!canAttemptBalanceReload(p, gun)) return false;
        if (nativeReloadAvailable(p, gun)) {
            PENDING.remove(p.getUUID());
            return false;
        }
        if (PENDING.containsKey(p.getUUID())) return true;
        int cost = balanceCost(gunType(gun));
        int balance = Malzeno.bal(p);
        int bullets = Math.min(maxAmmo(gun) - currentAmmo(gun), Math.abs(balance) / cost);
        if (bullets <= 0) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.low"), true);
            return true;
        }
        long end = p.level().getGameTime() + reloadTicks(gun);
        PENDING.put(p.getUUID(), new PendingReload(gun.copy(), bullets, cost, end));
        playReloadAnimation(p, gun);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.reload",bullets), true);
        return true;
    }

    private static void completeReload(ServerPlayer p, PendingReload pending) {
        ItemStack live = p.getMainHandItem();
        if (!ItemStack.isSameItemSameComponents(live, pending.gun())) return;
        if (nativeReloadAvailable(p, live)) {
            try {
                cOperator.getMethod("reload").invoke(gunOperator(p));
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            return;
        }
        int cost = pending.cost();
        int balance = Malzeno.bal(p);
        int missing = maxAmmo(live) - currentAmmo(live);
        int bullets = Math.min(missing, Math.min(pending.bullets(), Math.abs(balance) / cost));
        if (bullets <= 0) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.failed"), true);
            return;
        }
        try {
            Object g = cIGun.getMethod("getIGunOrNull", ItemStack.class).invoke(null, live);
            cIGun.getMethod("setCurrentAmmoCount", ItemStack.class, int.class)
                    .invoke(g, live, currentAmmo(live) + bullets);
        } catch (Throwable t) { return; }
        int next = balance < 0 ? balance + bullets * cost : balance - bullets * cost;
        Malzeno.bal(p, next);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.ammo",bullets,next), true);
        if(Diag.enabled()) Diag.log("[MZTAC] balance reload " + bullets + " bullets, balance " + balance + " -> " + next);
    }

    static void tickPending(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        var iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            var pending = entry.getValue();
            if (player == null || !player.isAlive() || !FinanceThrow.canBalanceReload(player)
                    || !ItemStack.isSameItemSameComponents(player.getMainHandItem(), pending.gun())) {
                iterator.remove();
                continue;
            }
            if (now >= pending.endTick()) {
                iterator.remove();
                completeReload(player, pending);
            }
        }
    }

    /** 注册开火事件（服务端），用于切 fire 动画。 */
    static void register() {
        if (!present()) return;
        try {
            Class<?> ev = Class.forName("com.tacz.guns.api.event.common.GunFireEvent");
            var add = net.neoforged.bus.api.IEventBus.class.getMethod("addListener", Class.class, java.util.function.Consumer.class);
            add.invoke(net.neoforged.neoforge.common.NeoForge.EVENT_BUS, ev, (java.util.function.Consumer<Object>) raw -> {
                try {
                    Object shooter = ev.getMethod("getShooter").invoke(raw);
                    if (!(shooter instanceof ServerPlayer sp)) return;
                    if (hasPending(sp)) {
                        ((net.neoforged.bus.api.ICancellableEvent) raw).setCanceled(true);
                        return;
                    }
                    if (!Malzeno.species(sp).equals("malzeno:maiden")) return;
                    ItemStack stack = (ItemStack) ev.getMethod("getGunItemStack").invoke(raw);
                    if (gunType(stack) == null) return;
                    Malzeno.State s = Malzeno.state(sp);
                    s.gunFireUntil = sp.level().getGameTime() + 4;
                } catch (Throwable ignored) {}
            });
            try {
                Class<?> reloadEv = Class.forName("com.tacz.guns.api.event.common.GunReloadEvent");
                var addReload = net.neoforged.bus.api.IEventBus.class.getMethod("addListener", EventPriority.class, Class.class, java.util.function.Consumer.class);
                addReload.invoke(net.neoforged.neoforge.common.NeoForge.EVENT_BUS, EventPriority.LOWEST, reloadEv, (java.util.function.Consumer<Object>) raw -> {
                    try {
                        Object shooter = reloadEv.getMethod("getEntity").invoke(raw);
                        if (!(shooter instanceof ServerPlayer sp)) return;
                        ItemStack stack = (ItemStack) reloadEv.getMethod("getGunItemStack").invoke(raw);
                        if (tryBalanceReload(sp, stack)) {
                            ((net.neoforged.bus.api.ICancellableEvent) raw).setCanceled(true);
                        }
                    } catch (Throwable ignored) {}
                });
            } catch (Throwable ignored) {}
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                    net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, TaczCompat::tickPending);
            if(Diag.enabled()) Diag.log("[Malzeno] TaCZ 联动已注册");
        } catch (Throwable t) {
            Diag.warn("[Malzeno] TaCZ 联动注册失败: " + t);
        }
    }
}
