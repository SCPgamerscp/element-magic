package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Ensures instantaneous effects (such as Instant Health / Instant Damage) that have been
 * granted a duration > 1 tick by Potion Empower actually apply as timed MobEffectInstances
 * when consumed via drinkable Potions, Splash Potions, or Tipped Arrows.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TimedInstantPotionHandler {
    private TimedInstantPotionHandler() {}

    @SubscribeEvent
    public static void onFinishDrinkingPotion(LivingEntityUseItemEvent.Finish event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        ItemStack stack = event.getItem();
        if (!(stack.getItem() instanceof PotionItem)) {
            return;
        }
        for (MobEffectInstance eff : PotionUtils.getMobEffects(stack)) {
            if (eff.getEffect().isInstantenous() && eff.getDuration() > 1) {
                entity.addEffect(new MobEffectInstance(
                        eff.getEffect(),
                        eff.getDuration(),
                        eff.getAmplifier(),
                        eff.isAmbient(),
                        eff.isVisible(),
                        eff.showIcon()
                ), entity);
            }
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide) {
            return;
        }

        if (projectile instanceof ThrownPotion thrown) {
            ItemStack item = thrown.getItem();
            if (item.is(Items.LINGERING_POTION)) {
                return;
            }
            List<MobEffectInstance> effects = PotionUtils.getMobEffects(item);
            boolean hasTimedInstant = false;
            for (MobEffectInstance eff : effects) {
                if (eff.getEffect().isInstantenous() && eff.getDuration() > 1) {
                    hasTimedInstant = true;
                    break;
                }
            }
            if (!hasTimedInstant) {
                return;
            }

            Entity owner = thrown.getOwner();
            AABB splashBox = thrown.getBoundingBox().inflate(4.0D, 2.0D, 4.0D);
            List<LivingEntity> targets = thrown.level().getEntitiesOfClass(LivingEntity.class, splashBox);
            for (LivingEntity target : targets) {
                if (!target.isAlive() || !target.isAffectedByPotions()) {
                    continue;
                }
                double distSq = thrown.distanceToSqr(target);
                if (distSq >= 16.0D) {
                    continue;
                }
                double scale = 1.0D - Math.sqrt(distSq) / 4.0D;
                for (MobEffectInstance eff : effects) {
                    if (eff.getEffect().isInstantenous() && eff.getDuration() > 1) {
                        int scaledDur = Math.max(1, (int) Math.round(eff.getDuration() * scale));
                        target.addEffect(new MobEffectInstance(
                                eff.getEffect(),
                                scaledDur,
                                eff.getAmplifier(),
                                eff.isAmbient(),
                                eff.isVisible(),
                                eff.showIcon()
                        ), owner != null ? owner : thrown);
                    }
                }
            }
        } else if (projectile instanceof Arrow arrow) {
            HitResult hit = event.getRayTraceResult();
            if (!(hit instanceof EntityHitResult entityHit)) {
                return;
            }
            Entity raw = entityHit.getEntity();
            LivingEntity target = null;
            if (raw instanceof LivingEntity living) {
                target = living;
            } else if (raw instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parentLiving) {
                target = parentLiving;
            }
            if (target == null || !target.isAlive()) {
                return;
            }

            CompoundTag arrowTag = arrow.saveWithoutId(new CompoundTag());
            List<MobEffectInstance> effects = PotionUtils.getAllEffects(arrowTag);
            Entity owner = arrow.getOwner();
            for (MobEffectInstance eff : effects) {
                if (eff.getEffect().isInstantenous() && eff.getDuration() > 1) {
                    int arrowDur = Math.max(1, eff.getDuration() / 8);
                    target.addEffect(new MobEffectInstance(
                            eff.getEffect(),
                            arrowDur,
                            eff.getAmplifier(),
                            eff.isAmbient(),
                            eff.isVisible(),
                            eff.showIcon()
                    ), owner != null ? owner : arrow);
                }
            }
        }
    }
}
