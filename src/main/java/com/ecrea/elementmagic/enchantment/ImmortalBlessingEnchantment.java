package com.ecrea.elementmagic.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 不死の加護 (Immortal Blessing)
 * - 防具4部位（頭・胴・脚・足）に付与可能
 * - 最大レベル5、バニラ防御系エンチャントと共存可能
 * - レア度 UNCOMMON（エンチャントテーブル・司書取引・戦利品で通常入手可能）
 * - 1レベルごとに被ダメージを90%カット（0.1倍）、回復力を2倍（2.0倍）
 * - 4部位すべてのレベルを完全乗算（最大合計Lv20: ダメージ 0.1^20倍 / 回復 2^20倍）
 */
public class ImmortalBlessingEnchantment extends Enchantment {
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public ImmortalBlessingEnchantment() {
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
        // Coexists with all vanilla protection and other enchantments
        return super.checkCompatibility(other);
    }
}
