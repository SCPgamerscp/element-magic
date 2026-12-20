package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.enchantment.ModEnchantments;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import io.redspace.ironsspellbooks.setup.Messages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles マナ再生倍化 (Mana Regen Multiplier):
 * - Applies native Iron's Spells attribute modifiers on each of the 4 armor slots:
 *   - MANA_REGEN: MULTIPLY_TOTAL by (2^level - 1) -> stacks multiplicatively across all 4 slots
 *   - MAX_MANA: ADDITION by (100 * level)
 *   - SPELL_POWER: MULTIPLY_BASE by (0.10 * level)
 * - Beyond Iron's Spells' 100.0 RangedAttribute cap on MANA_REGEN (totalLevel >= 7),
 *   applies the uncapped overflow mana regen on the standard 10-tick non-casting cycle.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ManaRegenMultiplierHandler {
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private static final Map<EquipmentSlot, UUID> MANA_REGEN_UUIDS = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, UUID> MAX_MANA_UUIDS = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, UUID> SPELL_POWER_UUIDS = new EnumMap<>(EquipmentSlot.class);

    static {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            MANA_REGEN_UUIDS.put(slot, UUID.nameUUIDFromBytes(
                    ("elementmagic:mana_regen_mult:regen:" + slot.getName()).getBytes(StandardCharsets.UTF_8)));
            MAX_MANA_UUIDS.put(slot, UUID.nameUUIDFromBytes(
                    ("elementmagic:mana_regen_mult:max_mana:" + slot.getName()).getBytes(StandardCharsets.UTF_8)));
            SPELL_POWER_UUIDS.put(slot, UUID.nameUUIDFromBytes(
                    ("elementmagic:mana_regen_mult:spell_power:" + slot.getName()).getBytes(StandardCharsets.UTF_8)));
        }
    }

    private ManaRegenMultiplierHandler() {}

    @SubscribeEvent
    public static void onItemAttributeModifier(ItemAttributeModifierEvent event) {
        EquipmentSlot slot = event.getSlotType();
        if (slot.getType() != EquipmentSlot.Type.ARMOR) {
            return;
        }

        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || LivingEntity.getEquipmentSlotForItem(stack) != slot) {
            return;
        }

        int level = EnchantmentHelper.getTagEnchantmentLevel(ModEnchantments.MANA_REGEN_MULTIPLIER.get(), stack);
        if (level <= 0) {
            return;
        }

        // 2^level multiplier via MULTIPLY_TOTAL (multiplies cleanly across all 4 armor slots)
        double regenMultDelta = Math.pow(2.0D, level) - 1.0D;
        event.addModifier(
                AttributeRegistry.MANA_REGEN.get(),
                new AttributeModifier(
                        MANA_REGEN_UUIDS.get(slot),
                        "Mana Regen Multiplier",
                        regenMultDelta,
                        AttributeModifier.Operation.MULTIPLY_TOTAL
                )
        );

        // +100 Max Mana per level
        event.addModifier(
                AttributeRegistry.MAX_MANA.get(),
                new AttributeModifier(
                        MAX_MANA_UUIDS.get(slot),
                        "Mana Regen Multiplier Max Mana",
                        100.0D * level,
                        AttributeModifier.Operation.ADDITION
                )
        );

        // +10% Spell Power per level
        event.addModifier(
                AttributeRegistry.SPELL_POWER.get(),
                new AttributeModifier(
                        SPELL_POWER_UUIDS.get(slot),
                        "Mana Regen Multiplier Spell Power",
                        0.10D * level,
                        AttributeModifier.Operation.MULTIPLY_BASE
                )
        );
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        if (!(event.player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        // Align with Iron's Spells' 10-tick mana regen cycle
        if (serverPlayer.tickCount % 10 != 0) {
            return;
        }

        Enchantment ench = ModEnchantments.MANA_REGEN_MULTIPLIER.get();
        int totalLevel = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = serverPlayer.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                totalLevel += EnchantmentHelper.getTagEnchantmentLevel(ench, stack);
            }
        }

        // Up to totalLevel 6 (2^6 = 64x), Iron's Spells' native MANA_REGEN attribute handles 100% of it.
        // At totalLevel >= 7 (2^7 = 128x > 100x RangedAttribute cap), apply the uncapped overflow regen.
        if (totalLevel < 7) {
            return;
        }

        MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
        if (magicData == null || magicData.isCasting()) {
            return;
        }

        double maxMana = serverPlayer.getAttributeValue(AttributeRegistry.MAX_MANA.get());
        float currentMana = magicData.getMana();
        if (currentMana >= maxMana) {
            return;
        }

        // Iron's Spells base regen per 10-tick cycle is ~1% of max mana (min 1.0) scaled by MANA_REGEN
        double baseCycleRegen = Math.max(1.0D, maxMana * 0.01D);
        double overflowMultiplier = Math.pow(2.0D, totalLevel) - 100.0D;
        double extraMana = Math.min(maxMana - currentMana, baseCycleRegen * overflowMultiplier);

        if (extraMana > 0.0D) {
            magicData.setMana((float) Math.min(maxMana, currentMana + extraMana));
            Messages.sendToPlayer(new SyncManaPacket(magicData), serverPlayer);
        }
    }
}
