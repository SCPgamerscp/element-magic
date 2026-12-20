package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.enchantment.ModEnchantments;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Handles 不死の加護 (Immortal Blessing):
 * - Sums enchantment level across all 4 armor slots (multiplicative stacking: 0.1^totalLevel damage, 2^totalLevel heal)
 * - Applies to ALL damage types without exception (including Void, magic, poison, wither, /kill, etc.) with no minimum floor
 * - Applies to ALL healing sources (natural regen, potions, spells, golden apples, etc.)
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ImmortalBlessingHandler {
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private ImmortalBlessingHandler() {}

    private static int getTotalImmortalBlessingLevel(LivingEntity entity) {
        Enchantment ench = ModEnchantments.IMMORTAL_BLESSING.get();
        int total = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                total += EnchantmentHelper.getTagEnchantmentLevel(ench, stack);
            }
        }
        return total;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity entity = event.getEntity();
        int totalLevel = getTotalImmortalBlessingLevel(entity);
        if (totalLevel <= 0) {
            return;
        }

        double reduced = (double) event.getAmount() * Math.pow(0.1D, totalLevel);
        if (Double.isNaN(reduced) || reduced <= 0.0D) {
            event.setAmount(0.0F);
        } else {
            event.setAmount((float) reduced);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity entity = event.getEntity();
        int totalLevel = getTotalImmortalBlessingLevel(entity);
        if (totalLevel <= 0) {
            return;
        }

        double boosted = (double) event.getAmount() * Math.pow(2.0D, totalLevel);
        if (Double.isNaN(boosted) || Double.isInfinite(boosted)) {
            event.setAmount(Float.MAX_VALUE * 0.5F);
        } else {
            event.setAmount((float) Math.min(boosted, Float.MAX_VALUE * 0.5D));
        }
    }
}
