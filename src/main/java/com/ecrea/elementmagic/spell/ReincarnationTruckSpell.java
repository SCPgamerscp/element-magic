package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.ReincarnationTruckEntity;
import com.ecrea.elementmagic.sound.ModSounds;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * 転生トラック (Reincarnation Truck)
 * - Evocation school, RARE rarity, max level 10
 * - Cast time (40 ticks / 2s), cooldown (8s), and mana (50 + 10/Lv) matched to LightningLanceSpell
 * - Damage: 5x LightningLanceSpell (baseSpellPower 70, spellPowerPerLevel 10)
 * - Summons a 3x3.5x8 Japanese box truck from a glowing magic circle in front of the caster,
 *   rushing straight forward at 2x BallLightning speed (1.2 blocks/tick), piercing all enemies
 *   with strong knockback, i-frame bypass, multipart boss support, and Reincarnation Flash.
 */
@AutoSpellConfig
public class ReincarnationTruckSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "reincarnation_truck");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(8)
            .build();

    public ReincarnationTruckSpell() {
        this.manaCostPerLevel = 10; // Same as LightningLanceSpell
        this.baseSpellPower = 70;   // 5x LightningLanceSpell (14)
        this.spellPowerPerLevel = 10; // 5x LightningLanceSpell (2)
        this.castTime = 40;         // Same as LightningLanceSpell (2 seconds)
        this.baseManaCost = 50;     // Same as LightningLanceSpell
    }

    public float getDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage",
                        Utils.stringTruncation(getDamage(spellLevel, caster), 1))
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
        return Optional.of(ModSounds.TRUCK_SUMMON.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(ModSounds.TRUCK_HORN.get());
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide) {
            Vec3 look = entity.getLookAngle().normalize();
            // Spawn from a magic circle directly in front of the caster
            Vec3 spawnPos = new Vec3(
                    entity.getX() + look.x * 4.5D,
                    Math.abs(look.y) < 0.25D ? entity.getY() : entity.getEyeY() - 1.2D + look.y * 4.5D,
                    entity.getZ() + look.z * 4.5D
            );
            Vec3 travelDir = Math.abs(look.y) < 0.25D
                    ? new Vec3(look.x, 0.0D, look.z).normalize()
                    : look;

            ReincarnationTruckEntity truck = new ReincarnationTruckEntity(
                    level, entity, spawnPos, travelDir, getDamage(spellLevel, entity));
            level.addFreshEntity(truck);

            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    ModSounds.TRUCK_HORN.get(), SoundSource.PLAYERS, 3.0F, 1.0F);
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
