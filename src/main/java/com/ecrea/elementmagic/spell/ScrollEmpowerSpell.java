package com.ecrea.elementmagic.spell;

import com.ecrea.elementmagic.ElementMagicMod;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 巻物強化 (Scroll Empower)
 * - Evocation school, UNCOMMON rarity, INSTANT cast, max level 10
 * - Raises the spell level of Scrolls in BOTH mainhand and offhand simultaneously by +spellLevel
 * - Uncapped limit-break (can exceed a spell's normal max level, up to Integer.MAX_VALUE)
 * - Can empower scrolls of this spell itself
 * - Empowers entire scroll stacks at once
 * - Cancels cast without consuming mana if neither hand holds a valid Scroll
 */
@AutoSpellConfig
public class ScrollEmpowerSpell extends AbstractSpell {
    private final ResourceLocation spellId =
            new ResourceLocation(ElementMagicMod.MOD_ID, "scroll_empower");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.UNCOMMON)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(10)
            .setCooldownSeconds(5)
            .build();

    public ScrollEmpowerSpell() {
        this.manaCostPerLevel = 10;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 1;
        this.castTime = 0;
        this.baseManaCost = 50;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.elementmagic.scroll_empower_levels", spellLevel)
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
        return Optional.of(SoundEvents.ENCHANTMENT_TABLE_USE);
    }

    private static boolean isValidScroll(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IScroll)) {
            return false;
        }
        ISpellContainer container = ISpellContainer.get(stack);
        if (container == null || container.isEmpty()) {
            return false;
        }
        SpellData data = container.getSpellAtIndex(0);
        return data != null && data != SpellData.EMPTY
                && data.getSpell() != null && data.getSpell() != SpellRegistry.none();
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        boolean hasMain = isValidScroll(entity.getItemInHand(InteractionHand.MAIN_HAND));
        boolean hasOff = isValidScroll(entity.getItemInHand(InteractionHand.OFF_HAND));
        if (!hasMain && !hasOff) {
            if (entity instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(
                        Component.translatable("ui.elementmagic.scroll_empower_no_scroll")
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
                if (!isValidScroll(stack)) {
                    continue;
                }
                ISpellContainer container = ISpellContainer.get(stack);
                SpellData data = container.getSpellAtIndex(0);
                AbstractSpell targetSpell = data.getSpell();
                int oldLevel = data.getLevel();
                long computed = (long) oldLevel + (long) bonus;
                int newLevel = (int) Math.min(Integer.MAX_VALUE, computed);

                ISpellContainer.createScrollContainer(targetSpell, newLevel, stack);
                entity.setItemInHand(hand, stack);

                upgradedSummary.add(
                        targetSpell.getDisplayName(entity instanceof ServerPlayer sp ? sp : null)
                                .copy()
                                .append(" Lv." + oldLevel + " -> Lv." + newLevel)
                );
            }

            if (!upgradedSummary.isEmpty()) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.25F);

                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.ENCHANT,
                            entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                            35, 0.6D, 0.6D, 0.6D, 0.8D);
                    serverLevel.sendParticles(ParticleTypes.END_ROD,
                            entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                            14, 0.45D, 0.45D, 0.45D, 0.08D);
                }

                if (entity instanceof ServerPlayer serverPlayer) {
                    MutableComponent msg = Component.translatable("ui.elementmagic.scroll_empower_success")
                            .withStyle(ChatFormatting.GOLD);
                    for (int i = 0; i < upgradedSummary.size(); i++) {
                        if (i > 0) {
                            msg.append(Component.literal(" / ").withStyle(ChatFormatting.GRAY));
                        }
                        msg.append(upgradedSummary.get(i).copy().withStyle(ChatFormatting.AQUA));
                    }
                    serverPlayer.displayClientMessage(msg, true);
                }
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
