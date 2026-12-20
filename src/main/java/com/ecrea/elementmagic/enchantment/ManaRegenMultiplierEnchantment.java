package com.ecrea.elementmagic.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * マナ再生倍化 (Mana Regen Multiplier)
 * - 防具4部位（頭・胴・脚・足）に最大レベル5まで付与可能
 * - レア度 UNCOMMON（エンチャントテーブル・司書取引・戦利品で通常入手可能）
 * - すべての他エンチャント（不死の加護・バニラ防御系など）と共存可能
 * - 1レベルごとに:
 *   - マナ再生 (MANA_REGEN) を 2^Lv 倍（4部位すべてで完全乗算・上限なし）
 *   - 最大マナ (MAX_MANA) を +100
 *   - スペルパワー (SPELL_POWER) を +10%
 */
public class ManaRegenMultiplierEnchantment extends Enchantment {
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public ManaRegenMultiplierEnchantment() {
        super(Rarity.UNCOMMON, EnchantmentCategory.ARMOR, ARMOR_SLOTS);
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public int getMinCost(int enchantmentLevel) {
        return 5 + (enchantmentLevel - 1) * 8;
    }

    @Override
    public int getMaxCost(int enchantmentLevel) {
        return getMinCost(enchantmentLevel) + 20;
    }

    @Override
    public boolean isTreasureOnly() {
        return false;
    }

    @Override
    public boolean isTradeable() {
        return true;
    }

    @Override
    public boolean isDiscoverable() {
        return true;
    }

    @Override
    public boolean isAllowedOnBooks() {
        return true;
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        return super.checkCompatibility(other);
    }
}
