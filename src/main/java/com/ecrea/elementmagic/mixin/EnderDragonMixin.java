package com.ecrea.elementmagic.mixin;

import com.ecrea.elementmagic.effect.ModMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

/**
 * Allows EnderDragon to receive 毒致死化 (Lethal Poison),
 * and allows MobEffects.POISON to apply while Lethal Poison is active.
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin {
    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void elementmagic$allowLethalPoison(MobEffectInstance effectInstance, @Nullable Entity source,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (effectInstance == null) {
            return;
        }
        EnderDragon self = (EnderDragon) (Object) this;
        boolean isLethal = effectInstance.getEffect() == ModMobEffects.LETHAL_POISON.get();
        boolean isPoisonWhileLethal = effectInstance.getEffect() == MobEffects.POISON
                && self.hasEffect(ModMobEffects.LETHAL_POISON.get());
        if (isLethal || isPoisonWhileLethal) {
            self.forceAddEffect(effectInstance, source);
            cir.setReturnValue(true);
        }
    }
}
