package com.ecrea.elementmagic.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * ブースト (Boost) buff effect granted by 大天使の翼 (Archangel's Wings).
 * Pressing Jump accelerates the player forward (both during Angel Wings gliding and ground jumps).
 */
public class BoostEffect extends MobEffect {
    public BoostEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
