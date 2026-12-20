package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.entity.boss.ApprenticeWitchBossEntity;
import com.ecrea.elementmagic.entity.boss.AsteriaBossEntity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntityAttributes {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.ASTERIA.get(), AsteriaBossEntity.createAttributes().build());
        event.put(ModEntities.APPRENTICE_WITCH.get(), ApprenticeWitchBossEntity.createAttributes().build());
    }
}
