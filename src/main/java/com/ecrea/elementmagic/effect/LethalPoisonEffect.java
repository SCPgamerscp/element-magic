package com.ecrea.elementmagic.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 毒致死化 (Lethal Poison) debuff effect.
 * Amplifier = spellLevel - 1 (so effective level = amplifier + 1, multiplier = 5 * level).
 */
public class LethalPoisonEffect extends MobEffect {
    public LethalPoisonEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
