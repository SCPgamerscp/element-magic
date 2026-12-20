package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.EnhancedElectrocuteProjectile;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.ironsspellbooks.spells.EntityCastData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

@AutoSpellConfig
public class EnhancedElectrocuteSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "enhanced_electrocute");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(SchoolRegistry.LIGHTNING_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(12)
            .build();

    public EnhancedElectrocuteSpell() {
        this.manaCostPerLevel = 1;
        this.baseSpellPower = 0;
        this.spellPowerPerLevel = 1;
        this.castTime = 100;
        this.baseManaCost = 3;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage",
                        Utils.stringTruncation(getDamage(spellLevel, caster), 2)),
                Component.translatable("ui.irons_spellbooks.distance",
                        Utils.stringTruncation((float) EnhancedElectrocuteProjectile.MAX_RANGE, 0))
        );
    }

    @Override
    public CastType getCastType() {
        return CastType.CONTINUOUS;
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
        return Optional.of(SoundRegistry.ELECTROCUTE_LOOP.get());
    }

    @Override
    public void onCast(Level world, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (playerMagicData.isCasting()
                && playerMagicData.getCastingSpell().getSpell().equals(this)
                && playerMagicData.getAdditionalCastData() instanceof EntityCastData entityCastData
                && entityCastData.getCastingEntity() instanceof EnhancedElectrocuteProjectile cone) {
            cone.setDealDamageActive();
        } else {
            EnhancedElectrocuteProjectile projectile = new EnhancedElectrocuteProjectile(world, entity);
            projectile.setPos(entity.position().add(0, entity.getEyeHeight() * 0.7, 0));
            projectile.setDamage(getDamage(spellLevel, entity));
            world.addFreshEntity(projectile);
            playerMagicData.setAdditionalCastData(new EntityCastData(projectile));
        }
        super.onCast(world, spellLevel, entity, castSource, playerMagicData);
    }

    /**
     * 3x the damage of Iron's Spells 'n Spellbooks' original ElectrocuteSpell.
     */
    public float getDamage(int spellLevel, LivingEntity caster) {
        return (1.0F + getSpellPower(spellLevel, caster) * 0.75F) * 3.0F;
    }

    @Override
    public boolean shouldAIStopCasting(int spellLevel, Mob mob, LivingEntity target) {
        double maxRange = EnhancedElectrocuteProjectile.MAX_RANGE;
        return mob.distanceToSqr(target) > (maxRange * maxRange) * 1.2D;
    }
}
