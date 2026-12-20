package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.AccumulatingPoisonEffect;
import com.ecrea.elementmagic.effect.DamageMultiplyEffect;
import com.ecrea.elementmagic.effect.DivineBlessingEffect;
import com.ecrea.elementmagic.effect.EffectMultiplyEffect;
import com.ecrea.elementmagic.effect.EternalFireEffect;
import com.ecrea.elementmagic.effect.FreezeMultiplyEffect;
import com.ecrea.elementmagic.effect.ModMobEffects;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.entity.projectile.AscensionCrossEntity;
import com.ecrea.elementmagic.entity.projectile.HeartOrbitEntity;
import com.ecrea.elementmagic.entity.projectile.MagicImpactCrossEntity;
import com.ecrea.elementmagic.entity.projectile.ShoeEntity;
import com.ecrea.elementmagic.entity.projectile.TimeStopFieldEntity;
import com.ecrea.elementmagic.entity.projectile.TouhouLaserEntity;
import com.ecrea.elementmagic.entity.projectile.TouhouPresetBulletProjectile;
import com.ecrea.elementmagic.entity.projectile.TridentBombProjectile;
import com.ecrea.elementmagic.entity.projectile.TridentShardEntity;
import com.ecrea.elementmagic.spell.AcidStormSpell;
import com.ecrea.elementmagic.spell.ClownpieceSpell;
import com.ecrea.elementmagic.spell.DanmakuMeisterSpell;
import com.ecrea.elementmagic.spell.DanmakuRainSpell;
import com.ecrea.elementmagic.spell.MeshOfLightAndDarknessSpell;
import com.ecrea.elementmagic.spell.PoisonSplashStormSpell;
import com.ecrea.elementmagic.spell.ScarletMeisterSpell;
import com.ecrea.elementmagic.spell.TheWorldSpell;
import com.ecrea.elementmagic.spell.TrueStarfallSpell;
import io.redspace.ironsspellbooks.entity.mobs.frozen_humanoid.FrozenHumanoid;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public class ModEvents {

    private static final Set<UUID> PROCESSING_EFFECT_MULTIPLY =
            Collections.synchronizedSet(new HashSet<>());
    private static final Map<UUID, List<MobEffectInstance>> PENDING_EFFECT_EXTENSIONS =
            new HashMap<>();
    private static final Map<UUID, Integer> PENDING_MULTIPART_IFRAME_RESETS = new HashMap<>();
    private static final Map<UUID, Vec3> PREV_POSITIONS = new HashMap<>();
    private static final Map<UUID, Integer> AFTERIMAGE_COUNTERS = new HashMap<>();
    private static final Map<UUID, Integer> PENDING_POISON_ACCUMULATION = new HashMap<>();

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide()
                || !projectile.getTags().contains(TrueStarfallSpell.TRUE_STARFALL_TAG)) {
            return;
        }

        float radius = 2.0f;
        if (projectile instanceof AbstractMagicProjectile magicProjectile) {
            radius = Math.max(radius, magicProjectile.getExplosionRadius());
        }
        Vec3 hit = event.getRayTraceResult().getLocation();
        final float impactRadius = radius;
        final Entity projectileOwner = projectile.getOwner();
        for (Entity target : projectile.level().getEntities(projectile, projectile.getBoundingBox().inflate(impactRadius),
                target -> target.distanceToSqr(hit) < impactRadius * impactRadius && target != projectileOwner)) {
            resetMultipartInvulnerable(target, true);
        }
        if (event.getRayTraceResult() instanceof EntityHitResult entityHitResult) {
            resetMultipartInvulnerable(entityHitResult.getEntity(), true);
        }
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        Entity attacker = event.getSource().getEntity();

        boolean attackerIsOwner = attacker != null
                && TimeStopFieldEntity.isOwnerOfActiveField(event.getEntity().level(), attacker);
        if (!attackerIsOwner && event.getSource().getDirectEntity() instanceof Projectile proj) {
            Entity projOwner = proj.getOwner();
            if (projOwner != null && TimeStopFieldEntity.isOwnerOfActiveField(event.getEntity().level(), projOwner)) {
                attackerIsOwner = true;
            }
        }

        if (!attackerIsOwner) {
            if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
                event.setCanceled(true);
                return;
            }
            if (attacker != null
                    && TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), attacker)) {
                event.setCanceled(true);
                return;
            }
        }

        if (event.getEntity() instanceof Player && event.getSource().getEntity() == event.getEntity()) {
            event.setCanceled(true);
            return;
        }

        Entity direct = event.getSource().getDirectEntity();
        if (direct != null) {
            Set<String> tags = direct.getTags();
            if (tags.contains(ClownpieceSpell.CLOWNPIECE_ARROW_TAG)
                    || tags.contains(MeshOfLightAndDarknessSpell.PROJECTILE_TAG)
                    || tags.contains(MeshOfLightAndDarknessSpell.LASER_TAG)
                    || tags.contains(TouhouPresetBulletProjectile.IFRAME_TAG)
                    || tags.contains(TouhouLaserEntity.IFRAME_TAG)
                    || tags.contains(TrueStarfallSpell.TRUE_STARFALL_TAG)
                    || tags.contains(TridentBombProjectile.IFRAME_TAG)
                    || tags.contains(TridentShardEntity.IFRAME_TAG)) {
                event.getEntity().invulnerableTime = 0;
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        if (PROCESSING_EFFECT_MULTIPLY.contains(entity.getUUID())) return;
        var emEffect = entity.getEffect(ModMobEffects.EFFECT_MULTIPLY.get());
        if (emEffect == null) return;
        var incoming = event.getEffectInstance();
        if (incoming == null || incoming.getEffect() == ModMobEffects.EFFECT_MULTIPLY.get()) return;
        if (incoming.getEffect().getCategory() != MobEffectCategory.HARMFUL) return;
        int newDuration = (int) (incoming.getDuration() * EffectMultiplyEffect.getMultiplier(emEffect.getAmplifier()));
        PENDING_EFFECT_EXTENSIONS.computeIfAbsent(entity.getUUID(), k -> new ArrayList<>())
                .add(new MobEffectInstance(incoming.getEffect(), newDuration, incoming.getAmplifier(),
                        incoming.isAmbient(), incoming.isVisible(), incoming.showIcon()));
    }

    @SubscribeEvent
    public static void onMobEffectAddedPoison(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        var apEffect = entity.getEffect(ModMobEffects.ACCUMULATING_POISON.get());
        if (apEffect == null) return;
        var incoming = event.getEffectInstance();
        if (incoming == null || incoming.getEffect() != MobEffects.POISON) return;

        var current = entity.getEffect(MobEffects.POISON);
        int currentDuration = (current != null) ? current.getDuration() : 0;
        int accumulated = currentDuration + incoming.getDuration();
        PENDING_POISON_ACCUMULATION.put(entity.getUUID(), accumulated);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        UUID uuid = entity.getUUID();

        Integer multipartResetTicks = PENDING_MULTIPART_IFRAME_RESETS.remove(uuid);
        if (multipartResetTicks != null) {
            entity.invulnerableTime = 0;
            entity.hurtTime = 0;
            entity.hurtDuration = 0;
            if (multipartResetTicks > 1) {
                PENDING_MULTIPART_IFRAME_RESETS.put(uuid, multipartResetTicks - 1);
            }
        }

        List<MobEffectInstance> pending = PENDING_EFFECT_EXTENSIONS.remove(uuid);
        if (pending != null) {
            PROCESSING_EFFECT_MULTIPLY.add(uuid);
            try {
                for (MobEffectInstance ext : pending) {
                    var cur = entity.getEffect(ext.getEffect());
                    if (cur == null || ext.getDuration() > cur.getDuration()) entity.addEffect(ext);
                }
            } finally {
                PROCESSING_EFFECT_MULTIPLY.remove(uuid);
            }
        }

        Integer accumulatedPoison = PENDING_POISON_ACCUMULATION.remove(uuid);
        if (accumulatedPoison != null) {
            var current = entity.getEffect(MobEffects.POISON);
            int amp = (current != null) ? current.getAmplifier() : 0;
            entity.addEffect(new MobEffectInstance(
                    MobEffects.POISON, accumulatedPoison, amp, false, true, true));
        }

        if (entity.getEffect(ModMobEffects.ETERNAL_FIRE.get()) != null
                && entity.getRemainingFireTicks() > 0
                && entity.getRemainingFireTicks() < 2147483600) {
            entity.setRemainingFireTicks(2147483647);
        }

        var iaEffect = entity.getEffect(ModMobEffects.ICE_AFTERIMAGE.get());
        if (iaEffect != null) {
            int counter = AFTERIMAGE_COUNTERS.getOrDefault(uuid, 0) + 1;
            AFTERIMAGE_COUNTERS.put(uuid, counter);
            Vec3 prevPos = PREV_POSITIONS.get(uuid);
            Vec3 currPos = entity.position();
            PREV_POSITIONS.put(uuid, currPos);
            if (counter >= 5 && prevPos != null && prevPos.distanceToSqr(currPos) >= 0.01) {
                AFTERIMAGE_COUNTERS.put(uuid, 0);
                float damage = 5.0f + iaEffect.getAmplifier();
                FrozenHumanoid shadow = new FrozenHumanoid(entity.level(), entity);
                shadow.setShatterDamage(damage);
                shadow.setDeathTimer(60);
                shadow.moveTo(prevPos.x, prevPos.y, prevPos.z, entity.getYRot(), entity.getXRot());
                entity.level().addFreshEntity(shadow);
            }
        } else {
            PREV_POSITIONS.remove(uuid);
            AFTERIMAGE_COUNTERS.remove(uuid);
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() != null
                && event.getSource().getDirectEntity() == null
                && TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getSource().getEntity())) {
            event.setCanceled(true);
            return;
        }

        Entity direct = event.getSource().getDirectEntity();
        if (direct != null && hasIframeBypassTag(direct.getTags())) {
            event.getEntity().invulnerableTime = 0;
        }

        var dmEffect = event.getEntity().getEffect(ModMobEffects.DAMAGE_MULTIPLY.get());
        if (dmEffect != null) {
            event.setAmount(event.getAmount() * DamageMultiplyEffect.getMultiplier(dmEffect.getAmplifier()));
        }

        var fmEffect = event.getEntity().getEffect(ModMobEffects.FREEZE_MULTIPLY.get());
        if (fmEffect != null && event.getSource().is(DamageTypes.FREEZE)) {
            event.setAmount(event.getAmount() * FreezeMultiplyEffect.getMultiplier(fmEffect.getAmplifier()));
        }

        var efEffect = event.getEntity().getEffect(ModMobEffects.ETERNAL_FIRE.get());
        if (efEffect != null && (event.getSource().is(DamageTypes.IN_FIRE) || event.getSource().is(DamageTypes.ON_FIRE))) {
            event.setAmount(event.getAmount() * EternalFireEffect.getMultiplier(efEffect.getAmplifier()));
        }

        var apEffect = event.getEntity().getEffect(ModMobEffects.ACCUMULATING_POISON.get());
        if (apEffect != null && event.getSource().is(DamageTypes.MAGIC)
                && event.getEntity().hasEffect(MobEffects.POISON)) {
            event.setAmount(event.getAmount() * AccumulatingPoisonEffect.getMultiplier(apEffect.getAmplifier()));
        }

        if (event.getSource().getEntity() instanceof LivingEntity blessed) {
            var dbEffect = blessed.getEffect(ModMobEffects.DIVINE_BLESSING.get());
            if (dbEffect != null) {
                event.setAmount(event.getAmount() * DivineBlessingEffect.getMultiplier(dbEffect.getAmplifier()));
            }
        }

        if (direct != null && direct.getTags().contains(DanmakuRainSpell.RAIN_TAG)) {
            LivingEntity hitTarget = event.getEntity();
            int spellLevel = 1;
            for (String tag : direct.getTags()) {
                if (tag.startsWith(DanmakuRainSpell.RAIN_TAG + "_lv")) {
                    try {
                        spellLevel = Integer.parseInt(tag.substring((DanmakuRainSpell.RAIN_TAG + "_lv").length()));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            int amplifier = spellLevel - 1;
            var existing = hitTarget.getEffect(ModMobEffects.WET.get());
            if (existing == null || existing.getAmplifier() < amplifier) {
                hitTarget.addEffect(new MobEffectInstance(
                        ModMobEffects.WET.get(), 600, amplifier, false, true, true));
            }
        }

        var dsEffect = event.getEntity().getEffect(ModMobEffects.DRAGON_SKIN.get());
        if (dsEffect != null) {
            event.setAmount(event.getAmount() * 0.25f);
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        Entity direct = event.getSource().getDirectEntity();
        if (direct != null && hasIframeBypassTag(direct.getTags())) {
            event.getEntity().invulnerableTime = 0;
        }
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (attacker == event.getEntity()) return;
        if (!attacker.hasEffect(ModMobEffects.VAMPIRE.get())) return;
        if (event.getAmount() <= 0.0f) return;

        attacker.heal(event.getAmount() * 2.0f);
    }

    private static boolean hasIframeBypassTag(Set<String> tags) {
        return tags.contains(TheWorldSpell.THE_WORLD_ARROW_TAG)
                || tags.contains(ScarletMeisterSpell.SCARLET_MEISTER_PROJECTILE_TAG)
                || tags.contains(AcidStormSpell.ACID_STORM_TAG)
                || tags.contains(PoisonSplashStormSpell.POISON_SPLASH_STORM_TAG)
                || tags.contains(TrueStarfallSpell.TRUE_STARFALL_TAG)
                || tags.contains(TridentBombProjectile.IFRAME_TAG)
                || tags.contains(TridentShardEntity.IFRAME_TAG)
                || tags.contains(DanmakuMeisterSpell.DANMAKU_MEISTER_PROJECTILE_TAG)
                || tags.contains(DanmakuMeisterSpell.DANMAKU_MEISTER_LASER_TAG)
                || tags.contains(MeshOfLightAndDarknessSpell.PROJECTILE_TAG)
                || tags.contains(MeshOfLightAndDarknessSpell.LASER_TAG)
                || tags.contains(TouhouPresetBulletProjectile.IFRAME_TAG)
                || tags.contains(TouhouLaserEntity.IFRAME_TAG);
    }

    private static void resetMultipartInvulnerable(Entity entity, boolean scheduleNextTicks) {
        LivingEntity target = getMultipartDamageRoot(entity);
        if (target == null) {
            return;
        }
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.hurtDuration = 0;
        if (scheduleNextTicks) {
            PENDING_MULTIPART_IFRAME_RESETS.merge(target.getUUID(), 2, Math::max);
        }
    }

    private static LivingEntity getMultipartDamageRoot(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return living;
        }
        if (entity instanceof EnderDragonPart part) {
            return part.parentMob;
        }
        if (entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity livingParent) {
            return livingParent;
        }
        return null;
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getSource().getDirectEntity() instanceof MagicImpactCrossEntity)) return;

        LivingEntity target = event.getEntity();
        AscensionCrossEntity ascension = new AscensionCrossEntity(ModEntities.ASCENSION_CROSS.get(), target.level());
        ascension.moveTo(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
        target.level().addFreshEntity(ascension);
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity().hasEffect(ModMobEffects.CURSE_OF_BLEEDING.get())) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity().hasEffect(ModMobEffects.ULTIMATE_EATER.get())) {
            event.setAmount(event.getAmount() * 3.0f);
        }
        var dbEffect = event.getEntity().getEffect(ModMobEffects.DIVINE_BLESSING.get());
        if (dbEffect != null) {
            event.setAmount(event.getAmount() * DivineBlessingEffect.getMultiplier(dbEffect.getAmplifier()));
        }
    }

    @SubscribeEvent
    public static void onLivingEntityUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingEntityUseItemTick(LivingEntityUseItemEvent.Tick event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingEntityUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (TimeStopFieldEntity.isFrozenByActiveField(event.getEntity().level(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMobEffectExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect() != ModMobEffects.SHOES_OF_DETERMINATION.get()) return;
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        UUID ownerUUID = entity.getUUID();
        entity.level().getEntitiesOfClass(
                ShoeEntity.class,
                entity.getBoundingBox().inflate(20),
                e -> ownerUUID.equals(e.getOwnerUUID())
        ).forEach(Entity::discard);
    }

    @SubscribeEvent
    public static void onHealingDeterminationExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() == null) return;
        if (event.getEffectInstance().getEffect() != ModMobEffects.HEALING_DETERMINATION.get()) return;
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        UUID ownerUUID = entity.getUUID();
        entity.level().getEntitiesOfClass(
                HeartOrbitEntity.class,
                entity.getBoundingBox().inflate(10),
                e -> ownerUUID.equals(e.getOwnerUUID())
        ).forEach(Entity::discard);
    }
}
