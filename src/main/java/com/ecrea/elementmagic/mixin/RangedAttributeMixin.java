package com.ecrea.elementmagic.mixin;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Expands upper clamp of RangedAttribute so high-tier bosses (7000 HP, 300 Armor)
 * and Astral Elixir (10,000,000,000 Spell Power & Max Mana) are not clamped by vanilla/mod defaults.
 */
@Mixin(RangedAttribute.class)
public abstract class RangedAttributeMixin {
    @Shadow
    @Final
    private double minValue;

    @Shadow
    @Final
    private double maxValue;

    @Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
    private void elementmagic$expandAttributeUpperCap(double value, CallbackInfoReturnable<Double> cir) {
        if (Double.isNaN(value)) {
            cir.setReturnValue(this.minValue);
            return;
        }
        double expandedMax = Math.max(this.maxValue, 1.0E12D);
        cir.setReturnValue(Mth.clamp(value, this.minValue, expandedMax));
    }
}
