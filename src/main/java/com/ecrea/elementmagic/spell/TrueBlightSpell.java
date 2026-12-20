package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.entity.PartEntity;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * 真疫病 (True Blight)
 * - Nature school, COMMON rarity, max level 10
 * - Matches Iron's Spells BlightSpell for cast type (LONG, 50 ticks), cooldown (90s), mana (60 + 20/Lv),
 *   targeting (single line-of-sight target, 32-block range, 0.35F radius, plus PartEntity boss support), and debuff handling
 * - Fixed 5-minute duration (6000 ticks) regardless of spell level
 * - Force-applies (to ALL mobs including Undead, Spiders, EnderDragon, Wither, and modded bosses):
 *   * Blight (Iron's Spells) at level (spellLevel * 2)
 *   * Poison Lv5 (amplifier 4)
 *   * Movement Slowdown Lv5 (amplifier 4)
 *   * Slowed (Iron's Spells) Lv5 (amplifier 4)
 */
@AutoSpellConfig
public class TrueBlightSpell extends AbstractSpell {
    public static final int DURATION_TICKS = 5 * 60 * 20; // 5 minutes (6000 ticks)
    private static final int TARGET_RANGE = 32;
    private static final float TARGET_RADIUS = 0.35F;

    private static final DustParticleOptions DARK_PURPLE_MIST =
            new DustParticleOptions(new Vector3f(0.30F, 0.05F, 0.44F), 1.6F);
    private static final DustParticleOptions TOXIC_GREEN_MIST =
            new DustParticleOptions(new Vector3f(0.16F, 0.90F, 0.24F), 1.5F);

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "true_blight");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(90)
            .build();

    public TrueBlightSpell() {
        this.manaCostPerLevel = 20;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 0;
        this.castTime = 50; // Same as BlightSpell
        this.baseManaCost = 60; // Same as BlightSpell
    }

    public int getBlightLevel(int spellLevel) {
        return Math.max(1, spellLevel * 2);
    }

    public int getBlightAmplifier(int spellLevel) {
        return getBlightLevel(spellLevel) - 1;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        int blightLevel = getBlightLevel(spellLevel);
        return List.of(
                Component.translatable("ui.irons_spellbooks.reduced_healing",
                        Utils.stringTruncation(blightLevel * 10.0D, 1)),
                Component.translatable("ui.irons_spellbooks.reduced_damage",
                        Utils.stringTruncation(blightLevel * 5.0D, 1)),
                Component.translatable("ui.irons_spellbooks.effect_length",
                        Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.elementmagic.true_blight_extras")
        );
    }

    @Override
    public CastType getCastType() {
        return CastType.LONG;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return defaultConfig;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return spellId;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(SoundRegistry.BLIGHT_BEGIN.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundRegistry.POISON_CAST.get());
    }

    private static LivingEntity resolveTarget(Entity hitEntity) {
        if (hitEntity instanceof LivingEntity living) {
            return living;
        }
        if (hitEntity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parentLiving) {
            return parentLiving;
        }
        return null;
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        // Same range (32) and radius (0.35F) as BlightSpell, with PartEntity support for EnderDragon / modded bosses
        HitResult hit = Utils.raycastForEntity(level, entity, TARGET_RANGE, true, TARGET_RADIUS);
        if (hit instanceof EntityHitResult entityHit) {
            LivingEntity target = resolveTarget(entityHit.getEntity());
            if (target != null && target != entity && target.isAlive()) {
                playerMagicData.setAdditionalCastData(new TargetEntityCastData(target));
                return true;
            }
        }
        if (entity instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.cast_error_target")
                            .withStyle(ChatFormatting.RED),
                    true
            );
        }
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (level instanceof ServerLevel serverLevel
                && playerMagicData.getAdditionalCastData() instanceof TargetEntityCastData targetData) {
            LivingEntity target = targetData.getTarget(serverLevel);
            if (target != null && target.isAlive()) {
                int blightAmp = getBlightAmplifier(spellLevel);

                // forceAddEffect ensures Undead, Spiders, EnderDragon, Wither, and modded bosses receive all debuffs
                target.forceAddEffect(new MobEffectInstance(
                        MobEffectRegistry.BLIGHT.get(), DURATION_TICKS, blightAmp, false, true, true
                ), entity);
                target.forceAddEffect(new MobEffectInstance(
                        MobEffects.POISON, DURATION_TICKS, 4, false, true, true
                ), entity);
                target.forceAddEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN, DURATION_TICKS, 4, false, true, true
                ), entity);
                target.forceAddEffect(new MobEffectInstance(
                        MobEffectRegistry.SLOWED.get(), DURATION_TICKS, 4, false, true, true
                ), entity);

                // Eerie plague + wither sound combo
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundRegistry.BLIGHT_BEGIN.get(), SoundSource.PLAYERS, 1.2F, 0.75F);
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.85F, 0.65F);

                // Dark purple x toxic green plague mist particles around target
                double cx = target.getX();
                double cy = target.getY() + target.getBbHeight() * 0.5D;
                double cz = target.getZ();
                double rx = Math.max(0.5D, target.getBbWidth() * 0.65D);
                double ry = Math.max(0.6D, target.getBbHeight() * 0.55D);

                serverLevel.sendParticles(DARK_PURPLE_MIST, cx, cy, cz, 32, rx, ry, rx, 0.04D);
                serverLevel.sendParticles(TOXIC_GREEN_MIST, cx, cy, cz, 28, rx, ry, rx, 0.04D);
                serverLevel.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 18, rx, ry, rx, 0.06D);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
