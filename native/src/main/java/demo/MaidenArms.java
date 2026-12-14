package demo;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.registries.DeferredItem;

/** Standalone equipment. The player's species and active skill are irrelevant. */
final class MaidenArms {
    static final DeferredItem<Item> MOON = Malzeno.ITEMS.register("moon_sword", () -> new ChargedSword(false));
    static final DeferredItem<Item> SUN = Malzeno.ITEMS.register("sun_blade", SunBlade::new);
    static final DeferredItem<Item> LEFT = Malzeno.ITEMS.register("sun_hook",
        () -> new ShieldItem(new Item.Properties().durability(336)));
    static final DeferredItem<Item> RIGHT = Malzeno.ITEMS.register("moon_hook", () -> new ChargedSword(true));
    private static final String MISSES = "malzeno_sun_misses", BLOCKS = "malzeno_hook_blocks";
    private static final String MARKS = "malzeno_moon_repairs";
    private static final ResourceKey<DamageType> BLEED = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.parse("malzeno:sun_bleed"));
    private static final EquipmentSlot[] REPAIR_SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    // Death is signalled before the XP drop. Require the actual killer, not the last player to tag it.
    private static final Map<LivingEntity,UUID> rewards = new WeakHashMap<>();

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, MaidenArms::block);
        bus.addListener(EventPriority.LOWEST, MaidenArms::death);
        bus.addListener(EventPriority.LOWEST, MaidenArms::experience);
        bus.addListener(EventPriority.LOWEST, MaidenArms::cleanse);
    }

    private static int count(ItemStack stack, String key) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getInt(key);
    }

    private static void setCount(ItemStack stack, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (value == 0) tag.remove(key);
            else tag.putInt(key, value);
        });
    }

    private static boolean paired(Player p) {
        return p.getMainHandItem().is(RIGHT.get()) && p.getOffhandItem().is(LEFT.get());
    }

    private static void block(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getBlocked()
            || event.getBlockedDamage() <= 0 || !paired(p) || !p.getUseItem().is(LEFT.get())) return;
        var stack = p.getMainHandItem();
        setCount(stack, BLOCKS, ArmsRules.nextBlock(count(stack, BLOCKS)));
    }

    private static float bonus(Player p) {
        return paired(p) ? ArmsRules.bonus(count(p.getMainHandItem(), BLOCKS)) : 0;
    }

    private static final class SunBlade extends SwordItem {
        // Use the netherite axe's attribute values without inheriting log stripping on use.
        SunBlade() {
            super(Tiers.NETHERITE, new Properties().fireResistant().attributes(
                AxeItem.createAttributes(Tiers.NETHERITE, 5f, -3f)));
        }

        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            boolean hit = super.hurtEnemy(stack, target, attacker);
            if (hit && attacker instanceof ServerPlayer player) {
                int misses = count(stack, MISSES);
                boolean proc = ArmsRules.bleeds(misses, player.getRandom().nextInt(100));
                setCount(stack, MISSES, proc ? 0 : Math.min(4, misses + 1));
                if (proc && target.isAlive()) {
                    var type = target.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLEED);
                    target.hurt(new DamageSource(type, player), 2 * ArmsRules.SUN_BASE);
                }
            }
            return hit;
        }
    }

    private static final class ChargedSword extends SwordItem {
        private final boolean hook;

        ChargedSword(boolean hook) {
            super(hook ? Tiers.DIAMOND : Tiers.NETHERITE,
                (hook ? new Properties() : new Properties().fireResistant())
                    .attributes(SwordItem.createAttributes(hook ? Tiers.DIAMOND : Tiers.NETHERITE, 3, -2.4f)));
            this.hook = hook;
        }

        @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 72000; }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            // Let vanilla dispatch use to the offhand shield while paired.
            if (hook && paired(player) && !player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
            if (!(user instanceof ServerPlayer p) || stack.isEmpty()) return;
            float power = BowItem.getPowerForTime(getUseDuration(stack, p) - left);
            if (power < .1f) return;
            var slot = LivingEntity.getSlotForHand(p.getUsedItemHand());
            boolean used = hook ? pull(p, power) : fire(p, power);
            if (used) {
                if (hook && bonus(p) > 0) setCount(stack, BLOCKS, 0);
                stack.hurtAndBreak(1, p, slot);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 1f, hook ? .8f : 1.2f);
            }
        }

        @Override public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
            return hook && source.getEntity() instanceof Player p ? damage * bonus(p) : 0;
        }

        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            boolean hit = super.hurtEnemy(stack, target, attacker);
            if (hit && hook && attacker instanceof ServerPlayer p && bonus(p) > 0) setCount(stack, BLOCKS, 0);
            return hit;
        }
    }

    private static boolean pull(ServerPlayer p, float power) {
        Vec3 start = p.getEyePosition(), end = start.add(p.getLookAngle().scale(3 + 7 * power));
        end = p.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p, start, end,
            p.getBoundingBox().expandTowards(end.subtract(start)).inflate(1),
            e -> e instanceof LivingEntity t && t.isPickable() && !t.isSpectator() && Combat.hostile(p, t),
            start.distanceToSqr(end));
        if (hit == null || !(hit.getEntity() instanceof LivingEntity t) || !p.hasLineOfSight(t)) return false;
        if (!t.hurt(p.damageSources().playerAttack(p), 7f * power * (1 + bonus(p)))) return false;
        Vec3 delta = p.position().subtract(t.position());
        double speed = Math.min(Math.max(0, delta.length() - 1.2) * .33, 1.8 * power);
        if (t.isAlive() && speed > 0) Malzeno.push(t, delta.normalize().scale(speed).add(0, .22 * power, 0));
        return true;
    }

    private static boolean fire(ServerPlayer p, float power) {
        var wave = new MalzenoWave(p.level(), p);
        var dir = p.getLookAngle();
        wave.setPos(p.getEyePosition());
        wave.dirYaw(p.getYRot());
        Malzeno.xRotOf(wave, p.getXRot());
        wave.setDeltaMovement(dir);
        wave.kind(1);
        wave.itemMoon = true;
        var cfg = Malzeno.skills.get("wave");
        int life = cfg != null && cfg.has("life") ? cfg.get("life").getAsInt() : 10;
        float speed = cfg != null && cfg.has("speed") ? cfg.get("speed").getAsFloat() : .9f;
        float radius = cfg != null && cfg.has("radius") ? cfg.get("radius").getAsFloat() : 2.2f;
        wave.setup(life, 9f * power, speed * (1f + .6f * power), radius);
        return p.level().addFreshEntity(wave);
    }

    static void moonHit(MalzenoWave wave, LivingEntity t, float damage) {
        if (!(wave.getOwner() instanceof ServerPlayer p) || !Combat.hostile(p, t) || !p.hasLineOfSight(t)) return;
        if (!t.hurt(p.damageSources().mobProjectile(wave, p), damage) || !t.isAlive()) return;
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 1), p);
        if (!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) return;
        var data = t.getPersistentData();
        var marks = data.getCompound(MARKS);
        long now = t.level().getGameTime();
        for (String key : new ArrayList<>(marks.getAllKeys())) if (marks.getLong(key) <= now) marks.remove(key);
        marks.putLong(p.getStringUUID(), now + 600);
        data.put(MARKS, marks);
    }

    private static void cleanse(MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide() && MobEffects.MOVEMENT_SLOWDOWN.equals(event.getEffect()))
            event.getEntity().getPersistentData().remove(MARKS);
    }

    private static void death(LivingDeathEvent event) {
        var t = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        boolean fatalWave = event.getSource().getDirectEntity() instanceof MalzenoWave w && w.itemMoon;
        if (fatalWave || (t.getPersistentData().getCompound(MARKS).getLong(p.getStringUUID()) > t.level().getGameTime()
            && t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))) rewards.put(t, p.getUUID());
    }

    private static void experience(LivingExperienceDropEvent event) {
        var owner = rewards.remove(event.getEntity());
        if (owner == null || !(event.getAttackingPlayer() instanceof ServerPlayer p) || !owner.equals(p.getUUID())) return;
        var gear = new ArrayList<ItemStack>();
        for (var slot : REPAIR_SLOTS) {
            var stack = p.getItemBySlot(slot);
            if (stack.isDamaged()) gear.add(stack);
        }
        int[] damage = gear.stream().mapToInt(ItemStack::getDamageValue).toArray();
        ArmsRules.repair(damage, event.getDroppedExperience());
        for (int i = 0; i < gear.size(); i++) gear.get(i).setDamageValue(damage[i]);
        // Leave the XP orbs intact, including vanilla Mending on pickup.
    }
}
