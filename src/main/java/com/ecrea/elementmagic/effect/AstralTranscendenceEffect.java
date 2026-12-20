package com.ecrea.elementmagic.effect;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/**
 * 星詠の超越 (Astral Transcendence)
 * Grants +10,000,000,000 Spell Power and +10,000,000,000 Max Mana while active.
 */
public class AstralTranscendenceEffect extends MobEffect {
    public static final double TRANSCENDENT_VALUE = 10_000_000_000.0D;

    public AstralTranscendenceEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap map, int amplifier) {
        super.addAttributeModifiers(entity, map, amplifier);
        if (entity instanceof ServerPlayer serverPlayer) {
            MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
            if (magicData != null) {
                magicData.setMana((float) TRANSCENDENT_VALUE);
            }
        }
    }
}
