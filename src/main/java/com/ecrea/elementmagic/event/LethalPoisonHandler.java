package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.List;
import java.util.Locale;

/**
 * Handles 毒致死化 (Lethal Poison) for ALL vanilla & modded mobs/bosses:
 * 1. Forces vanilla MobEffects.POISON to apply even to bosses that override addEffect()/canBeAffected()
 *    to return false (Cataclysm, Mowzie's, Twilight Forest, EnderDragon, Wither, Spiders, Undead, etc.)
 *    via MobEffectEvent.Applicable + universal forceAddEffect interceptors for:
 *    - Splash Poison Potions (ThrownPotion)
 *    - Lingering Poison Potions (AreaEffectCloud)
 *    - Poison Tipped Arrows (Arrow)
 *    - Iron's Spells / modded poison spells & attacks (LivingAttackEvent)
 * 2. Multiplies vanilla Poison tick damage (DamageTypes.MAGIC with null attacker while poisoned)
 *    by 5 * (lethalAmplifier + 1).
 * 3. Removes the vanilla 1.0 HP floor on Poison so targets at <= 1.0 HP still take poison ticks and die.
 * 4. Routes EnderDragon's poison ticks through dragon.hurt(dragon.head, ...).
 * 5. Emits rising toxic green and purple particles around afflicted targets.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LethalPoisonHandler {
    private static final DustParticleOptions TOXIC_GREEN =
            new DustParticleOptions(new Vector3f(0.17F, 0.90F, 0.29F), 1.15F);
    private static final DustParticleOptions TOXIC_PURPLE =
            new DustParticleOptions(new Vector3f(0.56F, 0.14F, 0.67F), 1.15F);

    private LethalPoisonHandler() {}

    private static LivingEntity resolveLiving(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return living;
        }
        if (entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parent) {
            return parent;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        MobEffectInstance incoming = event.getEffectInstance();
        if (incoming == null) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity == null) {
            return;
        }
        if (incoming.getEffect() == ModMobEffects.LETHAL_POISON.get()) {
            event.setResult(Event.Result.ALLOW);
            return;
        }
        if (incoming.getEffect() == MobEffects.POISON && entity.hasEffect(ModMobEffects.LETHAL_POISON.get())) {
            event.setResult(Event.Result.ALLOW);
        }
    }

    /**
     * Universal fallback for Splash Poison Potions and Poison Tipped Arrows against modded bosses
     * that override addEffect() to return false without calling Forge events.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Entity proj = event.getEntity();
        if (proj.level().isClientSide) {
            return;
        }

        // 1. Splash Potion of Poison
        if (proj instanceof ThrownPotion thrownPotion) {
            List<MobEffectInstance> effects = PotionUtils.getMobEffects(thrownPotion.getItem());
            MobEffectInstance poisonTemplate = null;
            for (MobEffectInstance inst : effects) {
                if (inst.getEffect() == MobEffects.POISON) {
                    poisonTemplate = inst;
                    break;
                }
            }
            if (poisonTemplate != null) {
                AABB splashBox = thrownPotion.getBoundingBox().inflate(4.0D, 2.0D, 4.0D);
                List<Entity> nearby = thrownPotion.level().getEntities(thrownPotion, splashBox);
                Entity owner = thrownPotion.getOwner();
                for (Entity e : nearby) {
                    LivingEntity living = resolveLiving(e);
                    if (living != null && living.isAlive() && living.hasEffect(ModMobEffects.LETHAL_POISON.get())) {
                        double distSq = thrownPotion.distanceToSqr(living);
                        if (distSq < 16.0D) {
                            double scale = 1.0D - Math.sqrt(distSq) / 4.0D;
                            int dur = Math.max(20, (int) (scale * poisonTemplate.getDuration() + 0.5D));
                            living.forceAddEffect(new MobEffectInstance(
                                    MobEffects.POISON, dur, poisonTemplate.getAmplifier(),
                                    poisonTemplate.isAmbient(), poisonTemplate.isVisible(), poisonTemplate.showIcon()
                            ), owner);
                        }
                    }
                }
            }
            return;
        }

        // 2. Poison Tipped Arrow
        if (proj instanceof Arrow arrow && event.getRayTraceResult() instanceof EntityHitResult entityHit) {
            LivingEntity target = resolveLiving(entityHit.getEntity());
            if (target == null || !target.isAlive() || !target.hasEffect(ModMobEffects.LETHAL_POISON.get())) {
                return;
            }
            List<MobEffectInstance> effects = PotionUtils.getAllEffects(arrow.saveWithoutId(new CompoundTag()));
            for (MobEffectInstance inst : effects) {
                if (inst.getEffect() == MobEffects.POISON) {
                    int dur = Math.max(20, inst.getDuration() / 8);
                    target.forceAddEffect(new MobEffectInstance(
                            MobEffects.POISON, dur, inst.getAmplifier(),
                            inst.isAmbient(), inst.isVisible(), inst.showIcon()
                    ), arrow.getOwner());
                    break;
                }
            }
        }
    }

    /**
     * Universal fallback for Iron's Spells poison spells and other modded poison attacks
     * hitting a modded boss whose addEffect() blocks MobEffects.POISON.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.hasEffect(ModMobEffects.LETHAL_POISON.get())) {
            return;
        }
        if (entity.hasEffect(MobEffects.POISON)) {
            return;
        }

        DamageSource source = event.getSource();
        if (isPoisonAttackSource(source)) {
            entity.forceAddEffect(new MobEffectInstance(MobEffects.POISON, 160, 0), source.getEntity());
        }
    }

    private static boolean isPoisonAttackSource(DamageSource source) {
        String msgId = source.getMsgId();
        if (msgId != null && msgId.toLowerCase(Locale.ROOT).contains("poison")) {
            return true;
        }
        Entity direct = source.getDirectEntity();
        if (direct != null && direct.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("poison")) {
            return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity entity = event.getEntity();
        MobEffectInstance lethalInst = entity.getEffect(ModMobEffects.LETHAL_POISON.get());
        if (lethalInst == null || !entity.hasEffect(MobEffects.POISON)) {
            return;
        }

        // Vanilla MobEffects.POISON deals DamageTypes.MAGIC with no attacker entity
        if (event.getSource().is(DamageTypes.MAGIC) && event.getSource().getEntity() == null) {
            int spellLevel = lethalInst.getAmplifier() + 1;
            float multiplier = 5.0F * spellLevel;
            event.setAmount(event.getAmount() * multiplier);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }

        MobEffectInstance lethalInst = entity.getEffect(ModMobEffects.LETHAL_POISON.get());
        if (lethalInst == null) {
            return;
        }

        // 1. Rising toxic green & purple particles while afflicted with Lethal Poison
        if (entity.tickCount % 4 == 0 && entity.level() instanceof ServerLevel serverLevel) {
            double x = entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 1.1D;
            double y = entity.getY() + entity.getRandom().nextDouble() * entity.getBbHeight();
            double z = entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 1.1D;
            serverLevel.sendParticles(TOXIC_GREEN, x, y, z, 1, 0.05D, 0.12D, 0.05D, 0.02D);

            double x2 = entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 1.1D;
            double y2 = entity.getY() + entity.getRandom().nextDouble() * entity.getBbHeight();
            double z2 = entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 1.1D;
            serverLevel.sendParticles(TOXIC_PURPLE, x2, y2, z2, 1, 0.05D, 0.12D, 0.05D, 0.02D);
        }

        // 2. Universal fallback for Lingering Poison Potions (AreaEffectCloud) on immune modded bosses
        if (entity.tickCount % 5 == 0) {
            List<AreaEffectCloud> clouds = entity.level().getEntitiesOfClass(
                    AreaEffectCloud.class, entity.getBoundingBox().inflate(0.5D));
            for (AreaEffectCloud cloud : clouds) {
                for (MobEffectInstance inst : cloud.getPotion().getEffects()) {
                    if (inst.getEffect() == MobEffects.POISON) {
                        int dur = Math.max(20, inst.getDuration() / 4);
                        entity.forceAddEffect(new MobEffectInstance(
                                MobEffects.POISON, dur, inst.getAmplifier(),
                                inst.isAmbient(), inst.isVisible(), inst.showIcon()
                        ), cloud.getOwner());
                        break;
                    }
                }
            }
        }

        // 3. Lethal finish & EnderDragon poison tick routing
        MobEffectInstance poisonInst = entity.getEffect(MobEffects.POISON);
        if (poisonInst == null) {
            return;
        }

        int interval = 25 >> poisonInst.getAmplifier();
        boolean shouldTick = interval <= 0 || (poisonInst.getDuration() % interval == 0);
        if (!shouldTick) {
            return;
        }

        if (entity instanceof EnderDragon dragon) {
            dragon.hurt(dragon.head, dragon.damageSources().magic(), 1.0F);
        } else if (entity.getHealth() <= 1.0F) {
            entity.hurt(entity.damageSources().magic(), 1.0F);
        }
    }
}
