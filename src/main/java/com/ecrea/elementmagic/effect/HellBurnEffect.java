package com.ecrea.elementmagic.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 地獄の火傷 (Hell Burn)
 * - 10 minutes (12000 ticks), level scales with Hell Domain Expansion spell level (Lv1-10)
 * - Multiplies burning (onFire / inFire) and lava damage by 10 * level
 * - Pierces fire immunity (Nether mobs, Fire Resistance) and bypasses invulnerability frames
 * - Does NOT affect Fire Magic spell damage
 * - Curable normally via milk; fire can be extinguished normally by water/rain
 */
public class HellBurnEffect extends MobEffect {
    public HellBurnEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    public static float getDamageMultiplier(int amplifier) {
        int level = Math.max(1, amplifier + 1);
        return 10.0F * level;
    }
}
