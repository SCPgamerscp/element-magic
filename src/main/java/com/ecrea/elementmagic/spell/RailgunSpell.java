package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.entity.projectile.RailgunBeamEntity;
import com.ecrea.elementmagic.entity.projectile.RailgunIronBlockProjectile;
import com.ecrea.elementmagic.particle.ModParticles;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * レールガン（Railgun）
 * マナのみで鉄ブロックを生成し、電磁加速してビームの尾を引きながら超高速発射する雷属性魔法。
 */
public class RailgunSpell extends AbstractSpell {

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "railgun");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(SchoolRegistry.LIGHTNING_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(12)
            .build();

    public RailgunSpell() {
        this.manaCostPerLevel = 15;
        this.baseSpellPower = 30;
        this.spellPowerPerLevel = 13;
        this.castTime = 24;
        this.baseManaCost = 60;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getDirectDamage(spellLevel, caster), 1)),
                Component.translatable("ui.elementmagic.railgun_shockwave_damage", Utils.stringTruncation(getShockwaveDamage(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", Utils.stringTruncation(getShockwaveRadius(spellLevel), 1))
        );
    }

    public float getDirectDamage(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }

    public float getShockwaveDamage(int spellLevel, LivingEntity caster) {
        return getDirectDamage(spellLevel, caster) * 0.6f;
    }

    public float getShockwaveRadius(int spellLevel) {
        return 3.5f + spellLevel * 0.35f;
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
        return Optional.of(SoundEvents.TRIDENT_THUNDER);
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (level instanceof ServerLevel serverLevel) {
            Vec3 muzzle = entity.getEyePosition().add(entity.getLookAngle().scale(1.25)).subtract(0, 0.1, 0);
            serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(), muzzle.x, muzzle.y, muzzle.z, 4, 0.28, 0.28, 0.28, 0.12);
            if (entity.tickCount % 3 == 0) {
                serverLevel.sendParticles(ModParticles.RAILGUN_BEAM_NODE.get(), muzzle.x, muzzle.y, muzzle.z, 1, 0.08, 0.08, 0.08, 0.02);
            }
            if (entity.tickCount % 8 == 0) {
                serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), muzzle.x, muzzle.y, muzzle.z, 0, 0.65D, 0.0D, 0.0D, 1.0D);
            }
        }
        super.onServerCastTick(level, spellLevel, entity, playerMagicData);
    }

    @Override
    public void onCast(Level world, int spellLevel, LivingEntity entity,
                       CastSource castSource, MagicData playerMagicData) {
        if (world instanceof ServerLevel serverLevel) {
            float directDamage = getDirectDamage(spellLevel, entity);
            float shockwaveDamage = getShockwaveDamage(spellLevel, entity);
            float shockwaveRadius = getShockwaveRadius(spellLevel);

            Vec3 look = entity.getLookAngle().normalize();
            Vec3 muzzle = entity.getEyePosition().add(look.scale(1.1)).subtract(0, 0.1, 0);

            // ビーム状の尾エンティティを発射地点に生成し、鉄ブロック弾と紐付け
            RailgunBeamEntity beam = new RailgunBeamEntity(world, muzzle, muzzle.add(look.scale(0.5)));
            world.addFreshEntity(beam);

            RailgunIronBlockProjectile projectile = new RailgunIronBlockProjectile(
                    world, entity, directDamage, shockwaveDamage, shockwaveRadius);
            projectile.setBeamEntity(beam);
            projectile.setPos(muzzle.x, muzzle.y, muzzle.z);
            projectile.launch(look, 4.5D);
            world.addFreshEntity(projectile);

            // オリジナルパーティクルによる発射マズル演出＆効果音
            serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), muzzle.x, muzzle.y, muzzle.z, 0, 1.45D, 0.0D, 0.0D, 1.0D);
            serverLevel.sendParticles(ModParticles.RAILGUN_BEAM_NODE.get(), muzzle.x, muzzle.y, muzzle.z, 8, 0.15, 0.15, 0.15, 0.05);
            serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(), muzzle.x, muzzle.y, muzzle.z, 32, 0.35, 0.35, 0.35, 0.45);
            serverLevel.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                    SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.3f, 1.4f);
            serverLevel.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                    SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.9f, 1.7f);

            // スニーク中でなければ軽い反動
            if (!entity.isCrouching()) {
                entity.push(-look.x * 0.45D, -look.y * 0.2D, -look.z * 0.45D);
                entity.hurtMarked = true;
            }
        }
        super.onCast(world, spellLevel, entity, castSource, playerMagicData);
    }
}
