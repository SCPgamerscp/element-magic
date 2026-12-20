package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.entity.boss.AsteriaBossEntity;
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
 * アステリア召喚 (Summon Asteria)
 * Usable both as a Scroll and inscribed in a Spellbook to summon the boss Asteria, the Stargazing Witch.
 */
@AutoSpellConfig
public class SummonAsteriaSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "summon_asteria");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(SchoolRegistry.ENDER_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(30)
            .build();

    public SummonAsteriaSpell() {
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
        return Optional.of(SoundEvents.BEACON_ACTIVATE);
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundEvents.END_PORTAL_SPAWN);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (level instanceof ServerLevel serverLevel) {
            Vec3 look = entity.getLookAngle();
            double sx = entity.getX() + look.x * 6.0D;
            double sy = entity.getY();
            double sz = entity.getZ() + look.z * 6.0D;

            AsteriaBossEntity asteria = ModEntities.ASTERIA.get().create(serverLevel);
            if (asteria != null) {
                asteria.moveTo(sx, sy, sz, entity.getYRot() + 180.0F, 0.0F);
                asteria.finalizeSpawn(
                        serverLevel,
                        serverLevel.getCurrentDifficultyAt(asteria.blockPosition()),
                        MobSpawnType.MOB_SUMMONED,
                        null,
                        null
                );
                serverLevel.addFreshEntity(asteria);
                serverLevel.sendParticles(ParticleTypes.END_ROD, sx, sy + 1.2D, sz, 60, 1.0D, 1.2D, 1.0D, 0.15D);
                serverLevel.sendParticles(ParticleTypes.WITCH, sx, sy + 1.0D, sz, 45, 0.8D, 1.0D, 0.8D, 0.1D);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
