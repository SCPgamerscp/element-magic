package com.ecrea.elementmagic;

import com.ecrea.elementmagic.config.ElementMagicConfig;
import com.ecrea.elementmagic.effect.ModMobEffects;
import com.ecrea.elementmagic.enchantment.ModEnchantments;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.item.ModCreativeTabs;
import com.ecrea.elementmagic.item.ModItems;
import com.ecrea.elementmagic.event.ModEvents;
import com.ecrea.elementmagic.event.SureHitProjectileHandler;
import com.ecrea.elementmagic.particle.ModParticles;
import com.ecrea.elementmagic.sound.ModSounds;
import com.ecrea.elementmagic.network.ModNetwork;
import com.ecrea.elementmagic.spell.ModSpells;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ElementMagicMod.MOD_ID)
public class ElementMagicMod {
    public static final String MOD_ID = "elementmagic";

    public ElementMagicMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ElementMagicConfig.COMMON_SPEC);

        ModMobEffects.register(modEventBus);
        ModEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModEnchantments.register(modEventBus);
        ModSpells.register(modEventBus);
        ModNetwork.register();

        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(ModEvents.class);
        MinecraftForge.EVENT_BUS.register(SureHitProjectileHandler.class);
    }
}
