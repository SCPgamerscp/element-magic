package com.ecrea.elementmagic.item;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.ModEntities;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElementMagicMod.MOD_ID);

    public static final RegistryObject<Item> ASTERIA_SPAWN_EGG = ITEMS.register("asteria_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ASTERIA, 0x3B1D5E, 0xF5D061, new Item.Properties()));

    public static final RegistryObject<Item> APPRENTICE_WITCH_SPAWN_EGG = ITEMS.register("apprentice_witch_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.APPRENTICE_WITCH, 0xE87AA4, 0xC9A7EB, new Item.Properties()));

    public static final RegistryObject<Item> ASTRAL_ELIXIR = ITEMS.register("astral_elixir",
            () -> new AstralElixirItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

    @SubscribeEvent
    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ASTERIA_SPAWN_EGG);
            event.accept(APPRENTICE_WITCH_SPAWN_EGG);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ASTRAL_ELIXIR);
        }
    }
}
