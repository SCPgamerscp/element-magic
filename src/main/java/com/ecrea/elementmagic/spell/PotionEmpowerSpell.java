package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ポーション強化 (Potion Empower)
 * - Evocation school, UNCOMMON (scales up to LEGENDARY at max level 10), INSTANT cast
 * - Cooldown 5s, light mana cost (30 + 10/Lv)
 * - Empowers Potions, Splash Potions, Lingering Potions, and Tipped Arrows in BOTH mainhand and offhand simultaneously
 * - Empowers entire stacks at once
 * - Increases every effect's level (amplifier) by +spellLevel (uncapped up to Minecraft's byte limit of 255 / Lv.256)
 *   and sets duration to (oldDuration * spellLevel) + 10 seconds (200 ticks) for ALL effects including Instant Health / Harming
 * - Supports buffs, debuffs, instantaneous effects, and modded potion effects
 * - Cancels cast without consuming mana if neither hand holds a valid item with effects
 */
@AutoSpellConfig
public class PotionEmpowerSpell extends AbstractSpell {
    // Minecraft 1.20.1 serializes MobEffectInstance amplifier as a byte in NBT (unsigned 0..255 = Lv.1..Lv.256)
    private static final int MAX_NBT_AMPLIFIER = 255;
    private static final int BONUS_DURATION_TICKS = 10 * 20; // +10 seconds (200 ticks)

    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "potion_empower");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(5)
            .build();

    public PotionEmpowerSpell() {
        this.manaCostPerLevel = 10;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 1;
        this.castTime = 0;
        this.baseManaCost = 30;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.elementmagic.potion_empower_level", spellLevel),
                Component.translatable("ui.elementmagic.potion_empower_duration", spellLevel)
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
        return Optional.of(SoundEvents.BREWING_STAND_BREW);
    }

    private static boolean isValidPotionOrArrow(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (!(stack.getItem() instanceof PotionItem) && !(stack.getItem() instanceof TippedArrowItem)) {
            return false;
        }
        return !PotionUtils.getMobEffects(stack).isEmpty();
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        boolean hasMain = isValidPotionOrArrow(entity.getItemInHand(InteractionHand.MAIN_HAND));
        boolean hasOff = isValidPotionOrArrow(entity.getItemInHand(InteractionHand.OFF_HAND));
        if (!hasMain && !hasOff) {
            if (entity instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(
                        Component.translatable("ui.elementmagic.potion_empower_no_target")
                                .withStyle(ChatFormatting.RED),
                        true
                );
            }
            return false;
        }
        return true;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide) {
            int bonus = Math.max(1, spellLevel);
            List<Component> upgradedSummary = new ArrayList<>();

            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = entity.getItemInHand(hand);
                if (!isValidPotionOrArrow(stack)) {
                    continue;
                }

                List<MobEffectInstance> existing = PotionUtils.getMobEffects(stack);
                if (existing.isEmpty()) {
                    continue;
                }

                // Preserve original display name and liquid color before clearing base Potion tag
                boolean hadCustomName = stack.hasCustomHoverName();
                Component originalName = stack.getHoverName().copy();
                int originalColor = PotionUtils.getColor(stack);

                List<MobEffectInstance> empowered = new ArrayList<>(existing.size());
                for (MobEffectInstance eff : existing) {
                    int oldAmp = eff.getAmplifier();
                    int newAmp = (int) Math.min(MAX_NBT_AMPLIFIER, (long) oldAmp + bonus);

                    int oldDur = Math.max(0, eff.getDuration());
                    // Multiply duration by spellLevel and add +10 seconds (200 ticks) bonus,
                    // including instantaneous effects (Instant Health / Harming) so they gain duration too.
                    long computedDur = (long) oldDur * bonus + BONUS_DURATION_TICKS;
                    int newDur = (int) Math.min(Integer.MAX_VALUE / 2L, computedDur);

                    empowered.add(new MobEffectInstance(
                            eff.getEffect(),
                            newDur,
                            newAmp,
                            eff.isAmbient(),
                            eff.isVisible(),
                            eff.showIcon()
                    ));
                }

                CompoundTag tag = stack.getOrCreateTag();
                // Remove base Potion tag so effects aren't duplicated by PotionUtils.getMobEffects
                tag.remove("Potion");
                if (!tag.contains("CustomPotionColor")) {
                    tag.putInt("CustomPotionColor", originalColor);
                }
                PotionUtils.setCustomEffects(stack, empowered);

                if (!hadCustomName) {
                    stack.setHoverName(originalName.copy().withStyle(style -> style.withItalic(false)));
                }

                entity.setItemInHand(hand, stack);

                upgradedSummary.add(
                        stack.getHoverName().copy()
                                .append(" (Lv+" + bonus + ", ×" + bonus + "+10s)")
                );
            }

            if (!upgradedSummary.isEmpty()) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.9F, 1.25F);
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.4F);

                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.WITCH,
                            entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                            28, 0.55D, 0.55D, 0.55D, 0.08D);
                    serverLevel.sendParticles(ParticleTypes.ENCHANT,
                            entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                            24, 0.5D, 0.5D, 0.5D, 0.6D);
                }

                if (entity instanceof ServerPlayer serverPlayer) {
                    MutableComponent msg = Component.translatable("ui.elementmagic.potion_empower_success")
                            .withStyle(ChatFormatting.GREEN);
                    for (int i = 0; i < upgradedSummary.size(); i++) {
                        if (i > 0) {
                            msg.append(Component.literal(" / ").withStyle(ChatFormatting.GRAY));
                        }
                        msg.append(upgradedSummary.get(i).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                    serverPlayer.displayClientMessage(msg, true);
                }
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
