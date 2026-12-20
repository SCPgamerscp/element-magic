package com.ecrea.elementmagic.mixin;

import com.ecrea.elementmagic.effect.ModMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows vanilla MobEffects.POISON to affect Spiders (and Cave Spiders)
 * when they are afflicted with 毒致死化 (Lethal Poison).
 */
@Mixin(Spider.class)
public abstract class SpiderMixin {
    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void elementmagic$allowPoisonWhenLethal(MobEffectInstance effectInstance, CallbackInfoReturnable<Boolean> cir) {
        Spider self = (Spider) (Object) this;
        if (effectInstance != null
                && effectInstance.getEffect() == MobEffects.POISON
                && self.hasEffect(ModMobEffects.LETHAL_POISON.get())) {
            cir.setReturnValue(true);
        }
    }
}
