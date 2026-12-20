package com.ecrea.elementmagic.enchantment;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Handles all effects of the 絶対不可壊 (Absolute Unbreakable) enchantment:
 * 1. Every second (20 ticks), scans the player's entire inventory (main, hotbar, armor, offhand),
 *    adds the Unbreakable NBT tag, and fully restores durability on damageable items.
 * 2. Prevents non-damageable consumables/items with Absolute Unbreakable from decreasing on use:
 *    - Totem of Undying (LivingUseTotemEvent)
 *    - Food, potions, milk, Astral Elixir, charged items (LivingEntityUseItemEvent Start/Finish/Stop on BOTH sides + full remote sync)
 *    - Iron's Spells scrolls (SpellOnCastEvent)
 *    - Throwables, blocks, spawn eggs, entity interactions, arrows (PlayerInteractEvent / ArrowLooseEvent)
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public class AbsoluteUnbreakableHandler {
    private static final Map<UUID, Map<InteractionHand, ItemStack>> PENDING_HAND_RESTORES = new HashMap<>();
    private static final Map<UUID, Map<Integer, ItemStack>> PENDING_SLOT_RESTORES = new HashMap<>();
    private static final Map<UUID, Map<InteractionHand, ItemStack>> ACTIVE_USE_SNAPSHOTS = new HashMap<>();

    public static boolean hasAbsoluteUnbreakable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.ABSOLUTE_UNBREAKABLE.get(), stack) > 0;
    }

    private static boolean isProtectedConsumable(ItemStack stack) {
        return stack != null && !stack.isEmpty() && !stack.isDamageableItem() && hasAbsoluteUnbreakable(stack);
    }

    private static void queueHandRestore(Player player, InteractionHand hand, ItemStack snapshot) {
        PENDING_HAND_RESTORES
                .computeIfAbsent(player.getUUID(), k -> new EnumMap<>(InteractionHand.class))
                .putIfAbsent(hand, snapshot.copy());
    }

    private static void applyUnbreakableAndRepair(ItemStack stack) {
        if (!hasAbsoluteUnbreakable(stack)) {
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.getBoolean("Unbreakable")) {
            tag.putBoolean("Unbreakable", true);
        }
        if (stack.isDamageableItem() && stack.getDamageValue() > 0) {
            stack.setDamageValue(0);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }

        // 1. Restore any non-damageable consumables that were used during this tick and force client sync
        UUID uuid = player.getUUID();
        boolean restoredAny = false;

        Map<InteractionHand, ItemStack> handMap = PENDING_HAND_RESTORES.remove(uuid);
        if (handMap != null && !handMap.isEmpty()) {
            for (Map.Entry<InteractionHand, ItemStack> entry : handMap.entrySet()) {
                InteractionHand hand = entry.getKey();
                ItemStack original = entry.getValue();
                ItemStack current = player.getItemInHand(hand);
                if (needsConsumableRestore(original, current)) {
                    player.setItemInHand(hand, original.copy());
                    restoredAny = true;
                }
            }
        }

        Map<Integer, ItemStack> slotMap = PENDING_SLOT_RESTORES.remove(uuid);
        if (slotMap != null && !slotMap.isEmpty()) {
            Inventory inv = player.getInventory();
            for (Map.Entry<Integer, ItemStack> entry : slotMap.entrySet()) {
                int slot = entry.getKey();
                ItemStack original = entry.getValue();
                ItemStack current = inv.getItem(slot);
                if (needsConsumableRestore(original, current)) {
                    inv.setItem(slot, original.copy());
                    restoredAny = true;
                }
            }
        }

        if (restoredAny) {
            // Force full remote sync so client never stays desynced at count - 1
            player.inventoryMenu.sendAllDataToRemote();
        }

        // 2. Every second (20 ticks), apply Unbreakable tag + full durability repair across entire inventory
        if (player.tickCount % 20 != 0) {
            return;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                applyUnbreakableAndRepair(stack);
            }
        }
    }

    private static boolean needsConsumableRestore(ItemStack original, ItemStack current) {
        if (current.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItem(original, current)) {
            return true;
        }
        return current.getCount() < original.getCount();
    }

    // === Totem of Undying protection ===
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingUseTotem(LivingUseTotemEvent event) {
        if (event.isCanceled()) {
            return;
        }
        ItemStack totem = event.getTotem();
        if (isProtectedConsumable(totem)) {
            // LivingEntity.checkTotemDeathProtection immediately calls totem.shrink(1) right after this event
            totem.grow(1);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.inventoryMenu.sendAllDataToRemote();
            }
        }
    }

    // === Iron's Spells Scroll protection ===
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpellCast(SpellOnCastEvent event) {
        if (event.getCastSource() != CastSource.SCROLL) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (isProtectedConsumable(stack)) {
                queueHandRestore(player, hand, stack);
            }
        }
    }

    // === Right-click items, blocks, and entity interactions ===
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide || event.getEntity().isCreative()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (isProtectedConsumable(stack)) {
            queueHandRestore(event.getEntity(), event.getHand(), stack);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || event.getEntity().isCreative()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (isProtectedConsumable(stack)) {
            queueHandRestore(event.getEntity(), event.getHand(), stack);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || event.getEntity().isCreative()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (isProtectedConsumable(stack)) {
            queueHandRestore(event.getEntity(), event.getHand(), stack);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClientSide || event.getEntity().isCreative()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (isProtectedConsumable(stack)) {
            queueHandRestore(event.getEntity(), event.getHand(), stack);
        }
    }

    // === Multi-tick use items (food, potions, milk, Astral Elixir, charged consumables, etc.) ===
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        ItemStack stack = event.getItem();
        if (isProtectedConsumable(stack)) {
            InteractionHand hand = player.getUsedItemHand();
            ACTIVE_USE_SNAPSHOTS
                    .computeIfAbsent(player.getUUID(), k -> new EnumMap<>(InteractionHand.class))
                    .put(hand, stack.copy());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.isCreative()) {
            return;
        }
        InteractionHand hand = player.getUsedItemHand();
        ItemStack original = event.getItem();

        if (player instanceof ServerPlayer serverPlayer) {
            Map<InteractionHand, ItemStack> activeMap = ACTIVE_USE_SNAPSHOTS.get(serverPlayer.getUUID());
            ItemStack snapshot = activeMap != null ? activeMap.remove(hand) : null;
            if (snapshot != null) {
                original = snapshot;
            }
        }

        if (isProtectedConsumable(original)) {
            ItemStack restored = original.copy();
            event.setResultStack(restored);
            if (player instanceof ServerPlayer serverPlayer) {
                queueHandRestore(serverPlayer, hand, restored);
                serverPlayer.inventoryMenu.sendAllDataToRemote();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseItemStop(LivingEntityUseItemEvent.Stop event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        InteractionHand hand = player.getUsedItemHand();
        Map<InteractionHand, ItemStack> activeMap = ACTIVE_USE_SNAPSHOTS.get(player.getUUID());
        ItemStack snapshot = activeMap != null ? activeMap.remove(hand) : null;
        if (snapshot != null && isProtectedConsumable(snapshot)) {
            queueHandRestore(player, hand, snapshot);
        }
    }

    // === Arrow / ammo protection ===
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.getLevel().isClientSide || event.getEntity().isCreative()) {
            return;
        }
        Player player = event.getEntity();
        ItemStack ammo = player.getProjectile(event.getBow());
        if (isProtectedConsumable(ammo)) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i) == ammo) {
                    PENDING_SLOT_RESTORES
                            .computeIfAbsent(player.getUUID(), k -> new HashMap<>())
                            .put(i, ammo.copy());
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        PENDING_HAND_RESTORES.remove(uuid);
        PENDING_SLOT_RESTORES.remove(uuid);
        ACTIVE_USE_SNAPSHOTS.remove(uuid);
    }
}
