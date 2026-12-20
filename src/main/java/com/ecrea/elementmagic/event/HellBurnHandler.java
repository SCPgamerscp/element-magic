package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.HellBurnEffect;
import com.ecrea.elementmagic.effect.ModMobEffects;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 地獄の火傷 (Hell Burn) handler:
 * - Multiplies burning (onFire / inFire) and lava damage by 10 * level
 * - Does NOT affect Fire Magic (SpellDamageSource)
 * - Pierces Fire Resistance & fire-immune mobs (Blaze, Wither, Ender Dragon, modded bosses)
 * - Bypasses invulnerability frames (invulnerableTime = 0)
 * - Allows normal extinguishing by water/rain and normal curing by milk
 * - Spawns intense hellfire, embers, lava, and dark smoke particles around affected enemies
 * - Uses dedicated death messages (death.attack.elementmagic.hell_burn / .player)
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public class HellBurnHandler {
    public static final String OWNER_TAG = "elementmagic_hell_burn_owner";
    private static final ThreadLocal<Boolean> APPLYING_HELL_BURN = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final class HellBurnDamageSource extends DamageSource {
        public HellBurnDamageSource(Holder<DamageType> type, @Nullable Entity directEntity, @Nullable Entity causingEntity) {
            super(type, directEntity, causingEntity);
        }

        @Override
        public Component getLocalizedDeathMessage(LivingEntity victim) {
            Entity attacker = this.getEntity();
            if (attacker != null && attacker != victim) {
                return Component.translatable(
                        "death.attack.elementmagic.hell_burn.player",
                        victim.getDisplayName(),
                        attacker.getDisplayName()
                );
            }
            return Component.translatable(
                    "death.attack.elementmagic.hell_burn",
                    victim.getDisplayName()
            );
        }
    }

    private static DamageSource createHellBurnSource(ServerLevel serverLevel, LivingEntity victim) {
        // Use MAGIC damage type holder so fireImmune() and MobEffects.FIRE_RESISTANCE never block it
        Holder<DamageType> typeHolder = serverLevel.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DamageTypes.MAGIC);

        Entity owner = null;
        CompoundTag data = victim.getPersistentData();
        if (data.hasUUID(OWNER_TAG)) {
            UUID uuid = data.getUUID(OWNER_TAG);
            owner = serverLevel.getEntity(uuid);
        }
        return new HellBurnDamageSource(typeHolder, owner, owner);
    }

    private static void applyBypassingHellBurnDamage(ServerLevel serverLevel, LivingEntity target, float amount) {
        if (amount <= 0.0F || !target.isAlive() || target.isRemoved()) {
            return;
        }
        if (Boolean.TRUE.equals(APPLYING_HELL_BURN.get())) {
            return;
        }
        APPLYING_HELL_BURN.set(Boolean.TRUE);
        try {
            DamageSource source = createHellBurnSource(serverLevel, target);
            target.invulnerableTime = 0;
            if (target instanceof EnderDragon dragon) {
                dragon.hurt(dragon.head, source, amount);
            } else {
                target.hurt(source, amount);
            }
        } finally {
            APPLYING_HELL_BURN.set(Boolean.FALSE);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        MobEffectInstance effect = entity.getEffect(ModMobEffects.HELL_BURN.get());
        if (effect == null) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) entity.level();
        float multiplier = HellBurnEffect.getDamageMultiplier(effect.getAmplifier());

        // Allow normal extinguishing by water/rain even for fire-immune mobs
        if (entity.isInWaterRainOrBubble()) {
            if (entity.getRemainingFireTicks() > 0) {
                entity.clearFire();
            }
        }

        // 1. Burning DoT: vanilla onFire deals 1.0F every 20 ticks -> 10 * level every 20 ticks
        if (entity.getRemainingFireTicks() > 0 && entity.tickCount % 20 == 0) {
            applyBypassingHellBurnDamage(serverLevel, entity, 1.0F * multiplier);
        }

        // 2. Lava contact damage: vanilla lava deals 4.0F every 10 ticks -> 40 * level every 10 ticks
        if (entity.isInLava() && entity.tickCount % 10 == 0) {
            applyBypassingHellBurnDamage(serverLevel, entity, 4.0F * multiplier);
        }

        // 3. Dedicated hellfire, ember, lava, and dark smoke particles around affected enemy
        if (entity.tickCount % 3 == 0) {
            double x = entity.getX();
            double y = entity.getY() + entity.getBbHeight() * 0.5D;
            double z = entity.getZ();
            double spreadXZ = Math.max(0.35D, entity.getBbWidth() * 0.55D);
            double spreadY = Math.max(0.4D, entity.getBbHeight() * 0.45D);

            serverLevel.sendParticles(ParticleHelper.FIRE, x, y, z, 5, spreadXZ, spreadY, spreadXZ, 0.04D);
            serverLevel.sendParticles(ParticleHelper.EMBERS, x, y, z, 4, spreadXZ, spreadY, spreadXZ, 0.06D);
            serverLevel.sendParticles(ParticleHelper.FIERY_SMOKE, x, y + spreadY * 0.4D, z, 3, spreadXZ, spreadY * 0.5D, spreadXZ, 0.03D);
            if (entity.tickCount % 6 == 0) {
                serverLevel.sendParticles(ParticleTypes.LAVA, x, y, z, 2, spreadXZ * 0.8D, spreadY * 0.5D, spreadXZ * 0.8D, 0.03D);
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + spreadY * 0.6D, z, 2, spreadXZ * 0.6D, 0.2D, spreadXZ * 0.6D, 0.02D);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (Boolean.TRUE.equals(APPLYING_HELL_BURN.get())) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        MobEffectInstance effect = entity.getEffect(ModMobEffects.HELL_BURN.get());
        if (effect == null) {
            return;
        }

        DamageSource source = event.getSource();
        // NEVER affect Fire Magic or any Iron's Spells spell damage
        if (source instanceof SpellDamageSource) {
            return;
        }

        // Prevent duplicate vanilla onFire / lava hits (handled with i-frame bypass + fire-immunity pierce in onLivingTick)
        if (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.LAVA)) {
            event.setCanceled(true);
            return;
        }

        // Multiply standing-in-fire (IN_FIRE) damage by 10 * level with i-frame bypass
        if (source.is(DamageTypes.IN_FIRE)) {
            event.setCanceled(true);
            float multiplier = HellBurnEffect.getDamageMultiplier(effect.getAmplifier());
            applyBypassingHellBurnDamage((ServerLevel) entity.level(), entity, event.getAmount() * multiplier);
        }
    }
}
