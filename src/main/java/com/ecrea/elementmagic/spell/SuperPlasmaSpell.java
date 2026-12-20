package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.SuperPlasmaEntity;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * 超電離気体（超プラズマ） (Super Ionized Plasma)
 * - Lightning school, LEGENDARY rarity, max level 10
 * - LONG cast (3s / 60 ticks), 45s cooldown, mana = half of Black Hole (150 + 50/Lv)
 * - Spawns a stationary 25-block radius super plasma sphere at target location (up to 100 blocks away)
 * - Pulls enemies from 200-block radius for 20 seconds, dealing 100..1000 tick damage + Blight Lv10 on contact
 * - Detonates in a non-destructive 200-block radius mega explosion (10x tick damage: 1,000..10,000)
 *   inflicting Blight Lv20, Slowness Lv10, and Slowed Lv10 for 1 minute
 */
@AutoSpellConfig
public class SuperPlasmaSpell extends AbstractSpell {
    private static final float CAST_RANGE = 100.0F;

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "super_plasma");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(SchoolRegistry.LIGHTNING_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(45)
            .build();

    public SuperPlasmaSpell() {
        this.manaCostPerLevel = 50; // Half of BlackHoleSpell (100)
        this.baseSpellPower = 100;
        this.spellPowerPerLevel = 100;
        this.castTime = 60; // 3 seconds
        this.baseManaCost = 150; // Half of BlackHoleSpell (300)
    }

    public float getTickDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }

    public float getExplosionDamage(int spellLevel, LivingEntity caster) {
        return getTickDamage(spellLevel, caster) * 10.0F;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.elementmagic.super_plasma_tick_damage",
                        Utils.stringTruncation(getTickDamage(spellLevel, caster), 1)),
                Component.translatable("ui.elementmagic.super_plasma_explosion_damage",
                        Utils.stringTruncation(getExplosionDamage(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius",
                        Utils.stringTruncation((float) SuperPlasmaEntity.EXPLOSION_RADIUS, 0))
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
        return Optional.of(SoundRegistry.THUNDERSTORM_PREPARE.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundRegistry.SHOCKWAVE_CAST.get());
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide) {
            HitResult hit = Utils.raycastForEntity(level, entity, CAST_RANGE, true);
            Vec3 spawnPos = hit.getLocation();

            SuperPlasmaEntity plasma = new SuperPlasmaEntity(level, entity, getTickDamage(spellLevel, entity));
            plasma.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            level.addFreshEntity(plasma);

            // Layered high-voltage plasma ignition sounds
            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundRegistry.SHOCKWAVE_CAST.get(), SoundSource.PLAYERS, 7.0F, 0.85F);
            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundRegistry.LIGHTNING_LANCE_CAST.get(), SoundSource.PLAYERS, 6.0F, 0.75F);
            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 5.0F, 1.15F);
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
