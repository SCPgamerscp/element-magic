package com.ecrea.elementmagic.sound;

import com.ecrea.elementmagic.ElementMagicMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElementMagicMod.MOD_ID);

    public static final RegistryObject<SoundEvent> ABYSS_BLAST_CHARGE = registerSoundEvent("abyss_blast_only_charge");
    public static final RegistryObject<SoundEvent> ABYSS_BLAST_SHOOT = registerSoundEvent("abyss_blast_only_shoot");
    public static final RegistryObject<SoundEvent> TRUCK_SUMMON = registerSoundEvent("truck_summon");
    public static final RegistryObject<SoundEvent> TRUCK_HORN = registerSoundEvent("truck_horn");
    public static final RegistryObject<SoundEvent> TRUCK_IMPACT = registerSoundEvent("truck_impact");
    public static final RegistryObject<SoundEvent> HELL_DOMAIN_CAST = registerSoundEvent("hell_domain_cast");
    public static final RegistryObject<SoundEvent> HELL_DOMAIN_EXPAND = registerSoundEvent("hell_domain_expand");
    public static final RegistryObject<SoundEvent> ASTERIA_BOSS_BGM = registerSoundEvent("asteria_boss_bgm");
    public static final RegistryObject<SoundEvent> APPRENTICE_WITCH_BGM = registerSoundEvent("apprentice_witch_bgm");

    private static RegistryObject<SoundEvent> registerSoundEvent(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ElementMagicMod.MOD_ID, name)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
