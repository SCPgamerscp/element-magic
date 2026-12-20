package com.ecrea.elementmagic.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 絶対不可壊 (Absolute Unbreakable)
 * - 耐久値のある全アイテム（武器・防具・ツール・エリトラ・盾・他Mod装備）および消耗品等の全アイテムに付与可能
 * - エンチャントテーブル・司書取引・チェスト戦利品で通常入手可能（レア度 UNCOMMON）
 * - 耐久力（Unbreaking）・修繕（Mending）と共存可能
 * - インベントリ内すべての対象アイテムに毎秒 Unbreakable タグ付与＋耐久値全回復
 * - 耐久値のないアイテム（消耗品等）に付与した場合は使用しても数が減らない
 */
public class AbsoluteUnbreakableEnchantment extends Enchantment {
    public AbsoluteUnbreakableEnchantment() {
        super(Rarity.UNCOMMON, EnchantmentCategory.BREAKABLE, EquipmentSlot.values());
    }

    @Override
    public int getMaxLevel() {
        return 1;
    }

    @Override
    public int getMinCost(int enchantmentLevel) {
        return 10;
    }

    @Override
    public int getMaxCost(int enchantmentLevel) {
        return 45;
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
    public boolean canEnchant(ItemStack stack) {
        // Allow all damageable items as well as non-damageable consumables via anvil/books
        return !stack.isEmpty();
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return !stack.isEmpty() && (stack.isDamageableItem() || super.canApplyAtEnchantingTable(stack));
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        // Coexists with Unbreaking, Mending, and all other enchantments
        return super.checkCompatibility(other);
    }
}
