package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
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
 * 投擲の王 (King of Throwing)
 * - Evocation school, UNCOMMON to LEGENDARY, max level 10
 * - INSTANT cast, 12s cooldown, low mana cost (30 + 8/Lv)
 * - Grants an 8-minute (9600 tick) buff that multiplies projectile velocity by 5 * spellLevel
 *   for the caster as well as nearby allies and summoned mobs.
 */
@AutoSpellConfig
public class KingOfThrowingSpell extends AbstractSpell {
    public static final int DURATION_TICKS = 8 * 60 * 20; // 8 minutes (9600 ticks)

    private static final DustParticleOptions GOLD_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.22F), 1.35F);
    private static final DustParticleOptions CYAN_DUST =
            new DustParticleOptions(new Vector3f(0.18F, 0.92F, 1.0F), 1.35F);

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "king_of_throwing");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(12)
            .build();

    public KingOfThrowingSpell() {
        this.manaCostPerLevel = 8;
        this.baseSpellPower = 5;
        this.spellPowerPerLevel = 5;
        this.castTime = 0;
        this.baseManaCost = 30;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        int mult = 5 * Math.max(1, spellLevel);
        return List.of(
                Component.translatable("ui.elementmagic.projectile_speed_multiplier", mult),
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1))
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
        return Optional.of(SoundEvents.BEACON_POWER_SELECT);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        int amplifier = Math.max(0, spellLevel - 1);
        entity.addEffect(new MobEffectInstance(
                ModMobEffects.KING_OF_THROWING.get(),
                DURATION_TICKS,
                amplifier,
                false,
                true,
                true
        ));

        if (level instanceof ServerLevel serverLevel) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.45F, 1.75F);

            double cx = entity.getX();
            double cy = entity.getY() + entity.getBbHeight() * 0.55D;
            double cz = entity.getZ();
            int ringPoints = 24;
            for (int i = 0; i < ringPoints; i++) {
                double angle = (Math.PI * 2.0D * i) / ringPoints;
                double rx = Math.cos(angle) * 1.45D;
                double rz = Math.sin(angle) * 1.45D;
                serverLevel.sendParticles(
                        (i % 2 == 0) ? GOLD_DUST : CYAN_DUST,
                        cx + rx, cy, cz + rz,
                        1, 0.02D, 0.08D, 0.02D, 0.02D
                );
                if (i % 3 == 0) {
                    serverLevel.sendParticles(
                            ParticleTypes.END_ROD,
                            cx + rx * 0.85D, cy + 0.15D, cz + rz * 0.85D,
                            1, 0.0D, 0.06D, 0.0D, 0.04D
                    );
                }
            }
        }

        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
