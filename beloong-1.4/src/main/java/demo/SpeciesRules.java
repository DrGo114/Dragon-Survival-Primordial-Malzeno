package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.ClawInventoryData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.penalty.ItemBlacklistPenalty;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class SpeciesRules {
    private static final ThreadLocal<Player> EATING = new ThreadLocal<>();
    private static final EquipmentSlot[] EQUIPMENT = {EquipmentSlot.OFFHAND, EquipmentSlot.CHEST,
        EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private SpeciesRules() {}

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST, SpeciesRules::stowEquipment);
        bus.addListener(EventPriority.HIGHEST, SpeciesRules::rightClick);
        bus.addListener(EventPriority.HIGHEST, SpeciesRules::startUse);
        bus.addListener(EventPriority.LOWEST, SpeciesRules::foodEffect);
    }

    public static ItemStack finishFood(Item item, ItemStack stack, Level level, Player player) {
        Player previous = EATING.get();
        EATING.set(player);
        try {
            return item.finishUsingItem(stack, level, player);
        } finally {
            if (previous == null) EATING.remove();
            else EATING.set(previous);
        }
    }

    private static void foodEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() == EATING.get()) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    static boolean restricted(Player player, ItemStack item) {
        return !item.isEmpty() && FormIds.PRIMORDIAL.equals(FormIds.species(player))
            && DragonStateProvider.getData(player).species().value().isItemBlacklisted(item);
    }

    private static void rightClick(PlayerInteractEvent.RightClickItem event) {
        if (!restricted(event.getEntity(), event.getItemStack())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    private static void startUse(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && restricted(player, event.getItem())) event.setCanceled(true);
    }

    // Run before Dragon Survival's normal Post listener, which drops blacklisted equipment.
    private static void stowEquipment(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !FormIds.PRIMORDIAL.equals(FormIds.species(player))) return;
        var species = DragonStateProvider.getData(player).species().value();
        for (var holder : species.penalties()) {
            if (!(holder.value().effect() instanceof ItemBlacklistPenalty rule)) continue;
            if (player.isUsingItem() && rule.isBlacklisted(player.getUseItem())) player.stopUsingItem();
            var inventory = player.getInventory();
            if (rule.isBlacklisted(inventory.getSelected())) deselect(player, rule);
            for (var slot : EQUIPMENT) {
                var stack = player.getItemBySlot(slot);
                if (stack.isEmpty() || !rule.isBlacklisted(stack)) continue;
                int dest = freeStorage(player, rule);
                if (dest < 0) continue;
                player.setItemSlot(slot, ItemStack.EMPTY);
                inventory.setItem(dest, stack);
                inventory.setChanged();
            }
            var claws = ClawInventoryData.getData(player).getContainer();
            for (int i = 0; i < claws.getContainerSize(); i++) {
                var stack = claws.getItem(i);
                if (stack.isEmpty() || !rule.isBlacklisted(stack)) continue;
                int dest = freeStorage(player, rule);
                if (dest < 0) break;
                inventory.setItem(dest, claws.removeItem(i, stack.getCount()));
                inventory.setChanged();
            }
            // DS skips the entire penalty in creative, including extra accessory slots.
            if (player.isCreative()) rule.apply(player, holder);
        }
    }

    private static int storageSlot(Inventory inventory) {
        int size = inventory.items.size();
        for (int n = 0; n < size; n++) {
            int i = (n + Inventory.getSelectionSize()) % size;
            if (i != inventory.selected && inventory.items.get(i).isEmpty()) return i;
        }
        return -1;
    }

    private static int freeStorage(ServerPlayer player, ItemBlacklistPenalty rule) {
        var inventory = player.getInventory();
        int dest = storageSlot(inventory);
        // Swapping hands can leave the selected slot as the only free space.
        if (dest < 0 && inventory.getSelected().isEmpty()) {
            deselect(player, rule);
            dest = storageSlot(inventory);
        }
        return dest;
    }

    private static void deselect(ServerPlayer player, ItemBlacklistPenalty rule) {
        var inventory = player.getInventory();
        int hotbar = Inventory.getSelectionSize();
        for (int offset = 1; offset < hotbar; offset++) {
            int slot = (inventory.selected + offset) % hotbar;
            if (!rule.isBlacklisted(inventory.items.get(slot))) {
                inventory.selected = slot;
                player.connection.send(new ClientboundSetCarriedItemPacket(slot));
                return;
            }
        }
        // Even a full hotbar can be cleared by swapping with a legal backpack slot.
        int dest = storageSlot(inventory);
        if (dest < 0) {
            for (int i = hotbar; i < inventory.items.size(); i++) {
                if (!rule.isBlacklisted(inventory.items.get(i))) { dest = i; break; }
            }
        }
        if (dest < 0) return;
        var held = inventory.getSelected();
        inventory.setItem(inventory.selected, inventory.items.get(dest));
        inventory.setItem(dest, held);
        inventory.setChanged();
    }
}
