package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * 大天使の翼 (Archangel's Wings)
 * - Holy school, COMMON rarity, max level 10
 * - Cast type (INSTANT), cooldown (120s), and mana cost (80 + 20/Lv) matched to AngelWingsSpell
 * - Grants Iron's Spells' Angel Wings effect for 20x AngelWingsSpell duration
 * - Also grants the custom ブースト (Boost) effect for the same duration, accelerating on Jump
 */
@AutoSpellConfig
public class ArchangelWingsSpell extends AbstractSpell {
    private static final float DURATION_MULTIPLIER = 20.0F;

    private static final DustParticleOptions HOLY_GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.88F, 0.35F), 1.4F);
    private static final DustParticleOptions HOLY_WHITE =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F, 0.96F), 1.4F);

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "archangel_wings");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(SchoolRegistry.HOLY_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(120) // Same as AngelWingsSpell
            .build();

    public ArchangelWingsSpell() {
        this.manaCostPerLevel = 20;   // Same as AngelWingsSpell
        this.baseSpellPower = 10;     // Same as AngelWingsSpell
        this.spellPowerPerLevel = 10; // Same as AngelWingsSpell
        this.castTime = 0;            // Same as AngelWingsSpell
        this.baseManaCost = 80;       // Same as AngelWingsSpell
    }

    public int getEffectDuration(int spellLevel, LivingEntity caster) {
        // AngelWingsSpell duration = getSpellPower(spellLevel, caster) * 20 ticks
        // Archangel's Wings = 20x AngelWingsSpell duration
        return Math.max(20, (int) (getSpellPower(spellLevel, caster) * 20.0F * DURATION_MULTIPLIER));
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length",
                        Utils.timeFromTicks(getEffectDuration(spellLevel, caster), 1))
        );
    }

    @Override
    public CastType getCastType() {
        return CastType.INSTANT;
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
        return Optional.empty();
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.ENDER_DRAGON_FLAP);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        int duration = getEffectDuration(spellLevel, entity);
        int amplifier = Math.max(0, spellLevel - 1);

        // Apply Iron's Spells' Angel Wings effect (20x duration)
        entity.addEffect(new MobEffectInstance(
                MobEffectRegistry.ANGEL_WINGS.get(),
                duration,
                0,
                false,
                true,
                true
        ), entity);

        // Apply custom Boost effect (same 20x duration)
        entity.addEffect(new MobEffectInstance(
                ModMobEffects.BOOST.get(),
                duration,
                amplifier,
                false,
                true,
                true
        ), entity);

        if (level instanceof ServerLevel serverLevel) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.45F);

            double cx = entity.getX();
            double cy = entity.getY() + entity.getBbHeight() * 0.55D;
            double cz = entity.getZ();
            for (int i = 0; i < 28; i++) {
                double angle = (Math.PI * 2.0D * i) / 28.0D;
                double rx = Math.cos(angle) * 1.6D;
                double rz = Math.sin(angle) * 1.6D;
                serverLevel.sendParticles(
                        (i % 2 == 0) ? HOLY_GOLD : HOLY_WHITE,
                        cx + rx, cy, cz + rz,
                        1, 0.05D, 0.15D, 0.05D, 0.03D
                );
                if (i % 3 == 0) {
                    serverLevel.sendParticles(
                            ParticleTypes.END_ROD,
                            cx + rx * 0.7D, cy + 0.3D, cz + rz * 0.7D,
                            1, 0.04D, 0.12D, 0.04D, 0.04D
                    );
                }
            }
        }

        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
