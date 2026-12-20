package com.ecrea.elementmagic.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 投擲の王 (King of Throwing) buff effect.
 * Amplifier = spellLevel - 1, so effective level = amplifier + 1 and
 * projectile speed multiplier = 5 * level (Lv1 = 5x .. Lv10 = 50x).
 */
public class KingOfThrowingEffect extends MobEffect {
    public KingOfThrowingEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
