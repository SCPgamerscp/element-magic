package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.entity.boss.ApprenticeWitchBossEntity;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * 見習いの魔女ルミナ召喚 (Summon Apprentice Witch Lumina)
 * Usable both as a Scroll and inscribed in a Spellbook to summon the boss Apprentice Witch Lumina.
 */
@AutoSpellConfig
public class SummonApprenticeWitchSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "summon_apprentice_witch");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(30)
            .build();

    public SummonApprenticeWitchSpell() {
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 0;
        this.castTime = 30;
        this.baseManaCost = 100;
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
        return Optional.of(SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.EVOKER_PREPARE_SUMMON);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (level instanceof ServerLevel serverLevel) {
            Vec3 look = entity.getLookAngle();
            double sx = entity.getX() + look.x * 6.0D;
            double sy = entity.getY();
            double sz = entity.getZ() + look.z * 6.0D;

            ApprenticeWitchBossEntity lumina = ModEntities.APPRENTICE_WITCH.get().create(serverLevel);
            if (lumina != null) {
                lumina.moveTo(sx, sy, sz, entity.getYRot() + 180.0F, 0.0F);
                lumina.finalizeSpawn(
                        serverLevel,
                        serverLevel.getCurrentDifficultyAt(lumina.blockPosition()),
                        MobSpawnType.MOB_SUMMONED,
                        null,
                        null
                );
                serverLevel.addFreshEntity(lumina);
                serverLevel.sendParticles(ParticleTypes.CHERRY_LEAVES, sx, sy + 1.2D, sz, 60, 1.0D, 1.2D, 1.0D, 0.15D);
                serverLevel.sendParticles(ParticleTypes.WITCH, sx, sy + 1.0D, sz, 40, 0.8D, 1.0D, 0.8D, 0.1D);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
