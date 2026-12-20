package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.entity.IMagicEntity;
import io.redspace.ironsspellbooks.api.events.CounterSpellEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.entity.mobs.AntiMagicSusceptible;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;

import java.util.List;

/**
 * 真・カウンタースペル (True Counterspell)
 * カウンタースペルの効果 + 対象の全エフェクトを除去する
 */
public class TrueCounterspellSpell extends AbstractSpell {

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "true_counterspell");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.RARE)
            .setSchoolResource(SchoolRegistry.ENDER_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(10)
            .build();

    public TrueCounterspellSpell() {
        this.manaCostPerLevel   = 1;
        this.baseSpellPower     = 1;
        this.spellPowerPerLevel = 1;
        this.castTime           = 0;
        this.baseManaCost       = 60;
    }

    @Override public CastType getCastType()              { return CastType.INSTANT; }
    @Override public DefaultConfig getDefaultConfig()    { return defaultConfig; }
    @Override public ResourceLocation getSpellResource() { return spellId; }

    @Override
    public void onCast(Level world, int spellLevel, LivingEntity entity,
                       CastSource castSource, MagicData playerMagicData) {

        Vec3 start = entity.getEyePosition();
        Vec3 end   = start.add(entity.getForward().normalize().scale(80));
        HitResult hitResult = Utils.raycastForEntity(
                entity.level(), entity, start, end, true, 0.35f,
                e -> !e.isSpectator() && e instanceof LivingEntity && e != entity);
        Vec3 forward = entity.getForward().normalize();

        if (hitResult instanceof EntityHitResult entityHitResult) {
            var hitEntity = entityHitResult.getEntity();

            if (!MinecraftForge.EVENT_BUS.post(new CounterSpellEvent(entity, hitEntity))) {

                // === カウンタースペルと同じ処理 ===
                if (hitEntity instanceof AntiMagicSusceptible antiMagic) {
                    if (antiMagic instanceof IMagicSummon summon) {
                        if (summon.getSummoner() == entity) {
                            if (summon instanceof Mob mob && mob.getTarget() == null) {
                                antiMagic.onAntiMagic(playerMagicData);
                            }
                        } else {
                            antiMagic.onAntiMagic(playerMagicData);
                        }
                    } else {
                        antiMagic.onAntiMagic(playerMagicData);
                    }
                } else if (hitEntity instanceof ServerPlayer serverPlayer) {
                    Utils.serverSideCancelCast(serverPlayer, true);
                    MagicData.getPlayerMagicData(serverPlayer)
                             .getPlayerRecasts().removeAll(RecastResult.COUNTERSPELL);
                } else if (hitEntity instanceof IMagicEntity magicEntity) {
                    magicEntity.cancelCast();
                }

                // === 追加効果: 全エフェクトを除去 ===
                if (hitEntity instanceof LivingEntity living) {
                    List.copyOf(living.getActiveEffectsMap().keySet())
                        .forEach(living::removeEffect);
                }
            }
        }

        // エンチャントパーティクルをビームとして描画
        double distance = entity.position().distanceTo(hitResult.getLocation());
        for (float i = 1; i < distance; i += 0.5f) {
            Vec3 pos = entity.getEyePosition().add(forward.scale(i));
            MagicManager.spawnParticles(world, ParticleTypes.ENCHANT,
                    pos.x, pos.y, pos.z, 1, 0, 0, 0, 0, false);
        }

        super.onCast(world, spellLevel, entity, castSource, playerMagicData);
    }
}
