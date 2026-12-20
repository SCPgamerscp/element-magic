package com.ecrea.elementmagic.item;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.enchantment.ModEnchantments;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ElementMagicMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> ELEMENT_MAGIC_TAB =
            CREATIVE_MODE_TABS.register("element_magic_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativetab.elementmagic.main"))
                    .icon(() -> new ItemStack(ModItems.ASTRAL_ELIXIR.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.ASTERIA_SPAWN_EGG.get());
                        output.accept(ModItems.APPRENTICE_WITCH_SPAWN_EGG.get());
                        output.accept(ModItems.ASTRAL_ELIXIR.get());

                        for (RegistryObject<Enchantment> entry : ModEnchantments.ENCHANTMENTS.getEntries()) {
                            if (entry.isPresent()) {
                                Enchantment ench = entry.get();
                                output.accept(EnchantedBookItem.createForEnchantment(
                                        new EnchantmentInstance(ench, Math.max(1, ench.getMaxLevel()))));
                            }
                        }

                        for (RegistryObject<AbstractSpell> entry : ModSpells.SPELLS.getEntries()) {
                            if (entry.isPresent()) {
                                AbstractSpell spell = entry.get();
                                if (spell.isEnabled()) {
                                    ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
                                    int maxLevel = Math.max(1, spell.getMaxLevel());
                                    ISpellContainer.createScrollContainer(spell, maxLevel, scroll);
                                    output.accept(scroll);
                                }
                            }
                        }
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
