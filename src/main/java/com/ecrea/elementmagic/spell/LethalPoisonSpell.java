package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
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
 * 毒致死化 (Lethal Poison)
 * - Nature school, RARE rarity, LONG cast (1s / 20 ticks), light mana cost
 * - Single line-of-sight target (range 48 blocks), including multipart bosses like EnderDragon
 * - Force-applies ONLY the Lethal Poison debuff for a fixed 3 minutes (3600 ticks) on ALL mobs
 * - Multiplies vanilla MobEffects.POISON damage by 5 * spellLevel, removes the 1 HP floor (lethal),
 *   and forces Poison to affect all poison-immune mobs (Undead, Spiders, Wither, EnderDragon, etc.)
 */
@AutoSpellConfig
public class LethalPoisonSpell extends AbstractSpell {
    public static final int DURATION_TICKS = 3 * 60 * 20; // 3 minutes (3600 ticks)
    private static final float TARGET_RANGE = 48.0F;

    private static final DustParticleOptions TOXIC_GREEN =
            new DustParticleOptions(new Vector3f(0.17F, 0.90F, 0.29F), 1.35F);
    private static final DustParticleOptions TOXIC_PURPLE =
            new DustParticleOptions(new Vector3f(0.56F, 0.14F, 0.67F), 1.35F);

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "lethal_poison");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(10)
            .build();

    public LethalPoisonSpell() {
        this.manaCostPerLevel = 5;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 1;
        this.castTime = 20; // 1 second
        this.baseManaCost = 30;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.elementmagic.lethal_poison_multiplier", 5 * spellLevel),
                Component.translatable("ui.irons_spellbooks.effect_length",
                        Utils.timeFromTicks(DURATION_TICKS, 1))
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
        return Optional.of(SoundEvents.BREWING_STAND_BREW);
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.SPLASH_POTION_BREAK);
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
        HitResult hit = Utils.raycastForEntity(level, entity, TARGET_RANGE, true, 0.45F);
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
                int amplifier = Math.max(0, spellLevel - 1);
                MobEffectInstance effectInst = new MobEffectInstance(
                        ModMobEffects.LETHAL_POISON.get(),
                        DURATION_TICKS,
                        amplifier,
                        false,
                        true,
                        true
                );
                // forceAddEffect ensures ALL mobs (including EnderDragon, Wither, and modded bosses) receive it
                target.forceAddEffect(effectInst, entity);

                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.65F, 1.35F);

                serverLevel.sendParticles(TOXIC_GREEN,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        24, target.getBbWidth() * 0.5D, target.getBbHeight() * 0.5D, target.getBbWidth() * 0.5D, 0.05D);
                serverLevel.sendParticles(TOXIC_PURPLE,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        24, target.getBbWidth() * 0.5D, target.getBbHeight() * 0.5D, target.getBbWidth() * 0.5D, 0.05D);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
