package com.ecrea.elementmagic.enchantment;

import com.ecrea.elementmagic.ElementMagicMod;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ElementMagicMod.MOD_ID);

    public static final RegistryObject<Enchantment> IMMORTAL_BLESSING =
            ENCHANTMENTS.register("immortal_blessing", ImmortalBlessingEnchantment::new);
    public static final RegistryObject<Enchantment> MANA_REGEN_MULTIPLIER =
            ENCHANTMENTS.register("mana_regen_multiplier", ManaRegenMultiplierEnchantment::new);
    public static final RegistryObject<Enchantment> ABSOLUTE_UNBREAKABLE =
            ENCHANTMENTS.register("absolute_unbreakable", AbsoluteUnbreakableEnchantment::new);

    private ModEnchantments() {}

    public static void register(IEventBus eventBus) {
        ENCHANTMENTS.register(eventBus);
    }
}
