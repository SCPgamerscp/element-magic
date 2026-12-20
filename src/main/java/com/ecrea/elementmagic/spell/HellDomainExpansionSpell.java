package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.HellDomainEntity;
import com.ecrea.elementmagic.sound.ModSounds;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/**
 * 地獄の領域展開 (Hell Domain Expansion)
 * - Fire school, RARE rarity, max level 10
 * - Cast time (33 ticks), cooldown (40s), mana (100 + 33/Lv) = 1/3 of BlackHoleSpell
 * - Damage: 5x FireballSpell per second = 5 * (5 + 5 * spellPower)
 * - 100-block dome lasting 3 minutes (3600 ticks), zero block destruction
 * - Applies Heat Surge's REND Lv20 for 5 minutes to enemies, buffs caster inside
 */
@AutoSpellConfig
public class HellDomainExpansionSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "hell_domain_expansion");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(SchoolRegistry.FIRE_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(40) // 1/3 of BlackHoleSpell (120s)
            .build();

    public HellDomainExpansionSpell() {
        this.manaCostPerLevel = 33;  // 1/3 of BlackHoleSpell (100)
        this.baseSpellPower = 1;     // FireballSpell base
        this.spellPowerPerLevel = 1; // FireballSpell per-level
        this.castTime = 33;          // 1/3 of BlackHoleSpell (100 ticks)
        this.baseManaCost = 100;     // 1/3 of BlackHoleSpell (300)
    }

    public float getDamage(int spellLevel, LivingEntity caster) {
        // Exact 5x FireballSpell damage: Fireball = 5 + 5 * getSpellPower
        return 5.0F * (5.0F + 5.0F * getSpellPower(spellLevel, caster));
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.aoe_damage",
                        Utils.stringTruncation(getDamage(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius",
                        Utils.stringTruncation(HellDomainEntity.DOMAIN_RADIUS, 0)),
                Component.translatable("ui.irons_spellbooks.effect_length",
                        Utils.timeFromTicks(HellDomainEntity.DOMAIN_DURATION, 1))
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
        return Optional.of(ModSounds.HELL_DOMAIN_CAST.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(ModSounds.HELL_DOMAIN_EXPAND.get());
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (level instanceof ServerLevel serverLevel) {
            float dmg = getDamage(spellLevel, entity);
            HellDomainEntity domain = new HellDomainEntity(serverLevel, entity, dmg, spellLevel);
            serverLevel.addFreshEntity(domain);

            // Immediately grant caster buffs
            HellDomainEntity.applyCasterBuffs(entity);

            // Domain expansion sound
            serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    ModSounds.HELL_DOMAIN_EXPAND.get(), SoundSource.PLAYERS, 4.0F, 1.0F);

            // Dramatic activation message & title banner to nearby players
            Component chatMsg = Component.translatable(
                    "message.elementmagic.hell_domain_expand",
                    entity.getDisplayName()
            );
            Component title = Component.translatable("title.elementmagic.hell_domain_expand")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            Component subtitle = Component.translatable("subtitle.elementmagic.hell_domain_expand")
                    .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC);

            AABB announceBox = entity.getBoundingBox().inflate(120.0D);
            for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, announceBox)) {
                player.sendSystemMessage(chatMsg);
                player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 35, 15));
                player.connection.send(new ClientboundSetTitleTextPacket(title));
                player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            }

            // Activation shockwave burst of Scorch & Magma Bomb particles
            double cx = entity.getX();
            double cy = entity.getY() + 1.0D;
            double cz = entity.getZ();
            serverLevel.sendParticles(ParticleTypes.FLASH, cx, cy, cz, 10, 0.4D, 0.4D, 0.4D, 0.0D);
            for (int i = 0; i < 120; i++) {
                double ang = (Math.PI * 2.0D * i) / 120.0D;
                double vx = Math.cos(ang);
                double vz = Math.sin(ang);
                serverLevel.sendParticles(ParticleHelper.FIRE, cx + vx * 2.0D, cy, cz + vz * 2.0D, 4, vx * 0.4D, 0.25D, vz * 0.4D, 0.28D);
                serverLevel.sendParticles(ParticleTypes.LAVA, cx + vx * 3.0D, cy, cz + vz * 3.0D, 1, 0.25D, 0.25D, 0.25D, 0.12D);
                serverLevel.sendParticles(ParticleHelper.FIERY_SMOKE, cx + vx * 2.5D, cy + 0.5D, cz + vz * 2.5D, 1, 0.25D, 0.35D, 0.25D, 0.1D);
            }
        }

        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
