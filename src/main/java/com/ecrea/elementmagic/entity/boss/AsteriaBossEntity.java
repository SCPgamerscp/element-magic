package com.ecrea.elementmagic.entity.boss;

import com.ecrea.elementmagic.config.ElementMagicConfig;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.item.ModItems;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import javax.annotation.Nullable;
import java.util.*;

/**
 * 星読みの魔女 アステリア (Asteria, the Stargazing Witch)
 * - Player-sized boss (0.6 x 1.8) with custom 79-bone GeckoLib model & 32 expressions
 * - Base HP 7000 x 3 Phases (scales in multiplayer), Armor 300, Knockback Resistance 1.0
 * - Constant 95% damage reduction + per-hit damage cap (5% of max HP)
 * - Regenerates 4 HP every second
 * - Continuously casts random Element Magic combat spells without cooldown (Lv10 -> Lv15 -> Lv20)
 * - Neutral to non-player mobs unless attacked; hostile to players with multiplayer target switching
 * - Purple BossBar, dramatic phase dialogues, custom BGM, drops 7-15x Lv50 Scrolls + 5-10x Astral Elixir
 */
public class AsteriaBossEntity extends AbstractSpellCastingMob {
    public static final double BASE_MAX_HEALTH = 7000.0D;
    public static final int MAX_PHASES = 3;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AsteriaBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE_SHIFT_TICKS =
            SynchedEntityData.defineId(AsteriaBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CAST_RELEASE_TICKS =
            SynchedEntityData.defineId(AsteriaBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HURT_EXPR_TICKS =
            SynchedEntityData.defineId(AsteriaBossEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.asteria.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.asteria.walk");
    private static final RawAnimation ANIM_CAST_LONG = RawAnimation.begin().thenLoop("animation.asteria.cast_long");
    private static final RawAnimation ANIM_CAST_INSTANT = RawAnimation.begin().thenPlay("animation.asteria.cast_instant");
    private static final RawAnimation ANIM_PHASE_SHIFT = RawAnimation.begin().thenPlay("animation.asteria.phase_shift");

    private static final RawAnimation EXPR_SERENE = RawAnimation.begin().thenLoop("animation.asteria.f01_serene");
    private static final RawAnimation EXPR_CHANT = RawAnimation.begin().thenLoop("animation.asteria.f02_chant");
    private static final RawAnimation EXPR_FOCUS = RawAnimation.begin().thenLoop("animation.asteria.f06_focus");
    private static final RawAnimation EXPR_FURY = RawAnimation.begin().thenLoop("animation.asteria.f07_fury");
    private static final RawAnimation EXPR_OUCH = RawAnimation.begin().thenLoop("animation.asteria.f23_ouch");
    private static final RawAnimation EXPR_SPELL = RawAnimation.begin().thenLoop("animation.asteria.f29_spell");
    private static final RawAnimation EXPR_NIGHT = RawAnimation.begin().thenLoop("animation.asteria.f30_night");

    private static final Set<String> EXCLUDED_UTILITY_SPELLS = Set.of(
            "summon_asteria",
            "summon_apprentice_witch",
            "enchant_synthesis",
            "enchant_separation",
            "resource_detection",
            "weather_control",
            "sun_reversal",
            "rare_drop_guarantee",
            "breeding_blessing",
            "torch_place",
            "glowstone_place",
            "scroll_empower",
            "potion_empower",
            "mass_break_hammer",
            "archangel_wings",
            "multiply"
    );

    private static List<AbstractSpell> cachedCombatSpells;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.elementmagic.asteria"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_10
    );

    private static final int SPELL_COOLDOWN_TICKS = 20; // Exact 1 second between spells (excluding cast time)
    private static final int TELEPORT_COOLDOWN_TICKS = 100; // 5 seconds between chase teleports

    private int scaledPlayerCount = 1;
    private boolean introAnnounced = false;
    private int spellCooldownTicks = 20;
    private int teleportCooldownTicks = 60;

    public AsteriaBossEntity(EntityType<? extends AbstractSpellCastingMob> type, Level level) {
        super(type, level);
        this.xpReward = 2000;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
                .add(Attributes.ARMOR, 300.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 20.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0D)
                .add(AttributeRegistry.SPELL_POWER.get(), 1.25D)
                .add(AttributeRegistry.MAX_MANA.get(), 100000.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_PHASE_SHIFT_TICKS, 0);
        this.entityData.define(DATA_CAST_RELEASE_TICKS, 0);
        this.entityData.define(DATA_HURT_EXPR_TICKS, 0);
    }

    public int getPhase() {
        return Mth.clamp(this.entityData.get(DATA_PHASE), 1, MAX_PHASES);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, Mth.clamp(phase, 1, MAX_PHASES));
        updateBossBarTitle();
    }

    public int getPhaseSpellLevel() {
        return switch (getPhase()) {
            case 2 -> 15;
            case 3 -> 20;
            default -> 10;
        };
    }

    public int getPhaseShiftTicks() {
        return this.entityData.get(DATA_PHASE_SHIFT_TICKS);
    }

    public int getCastReleaseTicks() {
        return this.entityData.get(DATA_CAST_RELEASE_TICKS);
    }

    public int getHurtExprTicks() {
        return this.entityData.get(DATA_HURT_EXPR_TICKS);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ContinuousElementMagicGoal(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        // Hostile to players; neutral to other mobs unless attacked by them
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag tag) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData, tag);
        if (level instanceof ServerLevel serverLevel) {
            updateMultiplayerHealthScaling(serverLevel, true);
            announceIntro(serverLevel);
        }
        return data;
    }

    public void announceIntro(ServerLevel serverLevel) {
        if (this.introAnnounced) {
            return;
        }
        this.introAnnounced = true;
        broadcastDialogue(
                serverLevel,
                "message.elementmagic.asteria.intro",
                "title.elementmagic.asteria.intro",
                "subtitle.elementmagic.asteria.intro",
                ChatFormatting.DARK_PURPLE,
                ChatFormatting.LIGHT_PURPLE
        );
        serverLevel.playSound(null, getX(), getY(), getZ(),
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5F, 1.15F);
    }

    private void updateBossBarTitle() {
        this.bossEvent.setName(Component.translatable(
                "bossbar.elementmagic.asteria",
                getPhase(),
                MAX_PHASES
        ).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
    }

    private void updateMultiplayerHealthScaling(ServerLevel serverLevel, boolean refillHealth) {
        List<ServerPlayer> nearby = getNearbyCombatPlayers(serverLevel, 64.0D);
        int count = Math.max(1, nearby.size());
        if (count > this.scaledPlayerCount || refillHealth) {
            this.scaledPlayerCount = Math.max(this.scaledPlayerCount, count);
            double newMax = BASE_MAX_HEALTH * (1.0D + 0.5D * (this.scaledPlayerCount - 1));
            AttributeInstance maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
            if (maxHpAttr != null) {
                double oldMax = maxHpAttr.getBaseValue();
                maxHpAttr.setBaseValue(newMax);
                if (refillHealth) {
                    this.setHealth((float) newMax);
                } else if (newMax > oldMax) {
                    this.heal((float) (newMax - oldMax));
                }
            }
        }
    }

    private List<ServerPlayer> getNearbyCombatPlayers(ServerLevel serverLevel, double radius) {
        AABB box = this.getBoundingBox().inflate(radius);
        return serverLevel.getEntitiesOfClass(ServerPlayer.class, box,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (!this.introAnnounced) {
            announceIntro(serverLevel);
        }

        // Tick down animation state timers
        int shiftTicks = getPhaseShiftTicks();
        if (shiftTicks > 0) {
            this.entityData.set(DATA_PHASE_SHIFT_TICKS, shiftTicks - 1);
        }
        int releaseTicks = getCastReleaseTicks();
        if (releaseTicks > 0) {
            this.entityData.set(DATA_CAST_RELEASE_TICKS, releaseTicks - 1);
        }
        int hurtTicks = getHurtExprTicks();
        if (hurtTicks > 0) {
            this.entityData.set(DATA_HURT_EXPR_TICKS, hurtTicks - 1);
        }

        // Exact 1-second (20 ticks) cooldown after casting finishes (excluding cast time)
        if (!this.isCasting() && getPhaseShiftTicks() <= 0 && this.spellCooldownTicks > 0) {
            this.spellCooldownTicks--;
        }

        // Regenerate 4 HP every second
        if (this.isAlive() && this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
            this.heal(4.0F);
        }

        // Chase teleport when target tries to flee or hide behind terrain
        if (this.teleportCooldownTicks > 0) {
            this.teleportCooldownTicks--;
        } else if (this.isAlive() && getPhaseShiftTicks() <= 0) {
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && target.level() == serverLevel) {
                double distSqr = this.distanceToSqr(target);
                boolean tooFar = distSqr > 22.0D * 22.0D;
                boolean hiddenBehindWall = distSqr > 14.0D * 14.0D && !this.hasLineOfSight(target);
                if (tooFar || hiddenBehindWall) {
                    performChaseTeleport(serverLevel, target);
                }
            }
        }

        // Multiplayer scaling & periodic target switching every 10 seconds
        if (this.tickCount % 100 == 0) {
            updateMultiplayerHealthScaling(serverLevel, false);
        }
        if (this.tickCount % 200 == 0) {
            List<ServerPlayer> players = getNearbyCombatPlayers(serverLevel, 48.0D);
            if (players.size() > 1) {
                ServerPlayer picked = players.get(this.random.nextInt(players.size()));
                this.setTarget(picked);
            }
        }

        // Cosmic aura particles scaling with phase
        if (this.tickCount % 4 == 0) {
            int count = getPhase() * 3;
            serverLevel.sendParticles(ParticleTypes.ENCHANT,
                    getX(), getY() + 1.1D, getZ(), count, 0.7D, 0.8D, 0.7D, 0.2D);
            if (getPhase() >= 2) {
                serverLevel.sendParticles(ParticleTypes.WITCH,
                        getX(), getY() + 1.0D, getZ(), getPhase() * 2, 0.6D, 0.7D, 0.6D, 0.05D);
            }
            if (getPhase() >= 3) {
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        getX(), getY() + 1.2D, getZ(), 3, 0.8D, 0.8D, 0.8D, 0.04D);
            }
        }

        updateBossBarTitle();
        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
    }

    @Override
    public void castComplete() {
        super.castComplete();
        if (!this.level().isClientSide) {
            this.entityData.set(DATA_CAST_RELEASE_TICKS, 12);
            this.spellCooldownTicks = SPELL_COOLDOWN_TICKS;
        }
    }

    @Override
    public void cancelCast() {
        super.cancelCast();
        if (!this.level().isClientSide) {
            this.spellCooldownTicks = SPELL_COOLDOWN_TICKS;
        }
    }

    public boolean canStartNextSpell() {
        return !this.isCasting() && getPhaseShiftTicks() <= 0 && this.spellCooldownTicks <= 0;
    }

    public boolean tryStartSpell(AbstractSpell spell, int spellLevel) {
        if (!canStartNextSpell()) {
            return false;
        }
        // Arm cooldown immediately so INSTANT spells that complete in the same tick's customServerAiStep cannot re-fire
        this.spellCooldownTicks = SPELL_COOLDOWN_TICKS;
        this.initiateCastSpell(spell, spellLevel);
        if (this.isCasting()) {
            this.announceSpellCast(spell, spellLevel);
            return true;
        }
        // Pre-cast condition failed; retry another spell quickly without spamming chat
        this.spellCooldownTicks = 5;
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide) {
            return super.hurt(source, amount);
        }

        // Allow /kill and void bypass
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }

        // Invulnerable briefly during phase transition animation
        if (getPhaseShiftTicks() > 0) {
            return false;
        }

        // Ignore self-inflicted spell collateral damage
        if (source.getEntity() == this) {
            return false;
        }

        // Constant 95% damage reduction
        float reduced = amount * 0.05F;

        // Per-hit damage cap (only resistance besides 95% reduction & 300 armor)
        float damageCap = Math.max(350.0F, this.getMaxHealth() * 0.05F);
        reduced = Math.min(reduced, damageCap);

        if (reduced <= 0.0F) {
            return false;
        }

        boolean didHurt = super.hurt(source, reduced);
        if (didHurt) {
            this.entityData.set(DATA_HURT_EXPR_TICKS, 10);
            if (this.getHealth() <= 0.0F && getPhase() < MAX_PHASES) {
                triggerNextPhase();
            }
        }
        return didHurt;
    }

    @Override
    public void die(DamageSource cause) {
        if (!this.level().isClientSide
                && !cause.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && getPhase() < MAX_PHASES) {
            triggerNextPhase();
            return;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            broadcastDialogue(
                    serverLevel,
                    "message.elementmagic.asteria.defeat",
                    "title.elementmagic.asteria.defeat",
                    "subtitle.elementmagic.asteria.defeat",
                    ChatFormatting.GOLD,
                    ChatFormatting.LIGHT_PURPLE
            );
        }
        super.die(cause);
    }

    private void triggerNextPhase() {
        int nextPhase = getPhase() + 1;
        setPhase(nextPhase);
        this.cancelCast();
        this.setHealth(this.getMaxHealth());
        this.deathTime = 0;
        this.clearFire();
        this.entityData.set(DATA_PHASE_SHIFT_TICKS, 34);

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0F, 1.35F);
            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.0D, getZ(), 2, 0.5D, 0.5D, 0.5D, 0.0D);
            serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.2D, getZ(), 80, 1.8D, 1.5D, 1.8D, 0.25D);
            serverLevel.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.0D, getZ(), 60, 1.5D, 1.2D, 1.5D, 0.15D);

            if (nextPhase == 2) {
                broadcastDialogue(
                        serverLevel,
                        "message.elementmagic.asteria.phase2",
                        "title.elementmagic.asteria.phase2",
                        "subtitle.elementmagic.asteria.phase2",
                        ChatFormatting.LIGHT_PURPLE,
                        ChatFormatting.YELLOW
                );
            } else {
                broadcastDialogue(
                        serverLevel,
                        "message.elementmagic.asteria.phase3",
                        "title.elementmagic.asteria.phase3",
                        "subtitle.elementmagic.asteria.phase3",
                        ChatFormatting.DARK_RED,
                        ChatFormatting.DARK_PURPLE
                );
            }
        }
    }

    private void performChaseTeleport(ServerLevel serverLevel, LivingEntity target) {
        Vec3 dest = findSafeTeleportPosition(serverLevel, target);

        // Departure effects
        serverLevel.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0D, getZ(), 45, 0.6D, 0.9D, 0.6D, 0.25D);
        serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0D, getZ(), 18, 0.5D, 0.8D, 0.5D, 0.08D);
        serverLevel.playSound(null, getX(), getY(), getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.4F, 1.15F);

        this.teleportTo(dest.x, dest.y, dest.z);
        this.fallDistance = 0.0F;
        this.getNavigation().stop();
        this.getLookControl().setLookAt(target, 180.0F, 90.0F);
        this.teleportCooldownTicks = TELEPORT_COOLDOWN_TICKS;

        // Arrival effects
        serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, dest.x, dest.y + 1.0D, dest.z, 50, 0.6D, 0.9D, 0.6D, 0.15D);
        serverLevel.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.0D, dest.z, 24, 0.6D, 0.9D, 0.6D, 0.12D);
        serverLevel.playSound(null, dest.x, dest.y, dest.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 1.25F);

        Component msg = Component.translatable("message.elementmagic.asteria.teleport");
        AABB box = this.getBoundingBox().inflate(96.0D);
        Set<ServerPlayer> recipients = new HashSet<>(serverLevel.getEntitiesOfClass(ServerPlayer.class, box));
        if (target instanceof ServerPlayer sp) {
            recipients.add(sp);
        }
        for (ServerPlayer player : recipients) {
            player.sendSystemMessage(msg);
        }
    }

    private Vec3 findSafeTeleportPosition(ServerLevel serverLevel, LivingEntity target) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double radius = 4.5D + this.random.nextDouble() * 4.0D;
            double cx = target.getX() + Math.cos(angle) * radius;
            double cz = target.getZ() + Math.sin(angle) * radius;
            int baseY = Mth.floor(target.getY());

            for (int dy = 3; dy >= -4; dy--) {
                double cy = baseY + dy;
                BlockPos below = BlockPos.containing(cx, cy - 0.5D, cz);
                boolean hasFloor = serverLevel.getBlockState(below).blocksMotion();
                if (!hasFloor && target.onGround()) {
                    continue;
                }
                AABB testBox = this.getBoundingBox().move(cx - getX(), cy - getY(), cz - getZ());
                if (serverLevel.noCollision(this, testBox)) {
                    return new Vec3(cx, cy, cz);
                }
            }
        }
        return new Vec3(target.getX(), target.getY() + 0.2D, target.getZ());
    }

    public void announceSpellCast(AbstractSpell spell, int spellLevel) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        String spellLangKey = "spell." + spell.getSpellResource().getNamespace() + "." + spell.getSpellResource().getPath();
        Component spellName = Component.translatable(spellLangKey);
        Component msg = Component.translatable("message.elementmagic.asteria.cast_spell", spellName, spellLevel);
        AABB box = this.getBoundingBox().inflate(96.0D);
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, box)) {
            player.sendSystemMessage(msg);
        }
    }

    private void broadcastDialogue(ServerLevel serverLevel, String chatKey, String titleKey, String subtitleKey,
                                   ChatFormatting titleColor, ChatFormatting subtitleColor) {
        Component chatMsg = Component.translatable(chatKey);
        Component title = Component.translatable(titleKey).withStyle(titleColor, ChatFormatting.BOLD);
        Component subtitle = Component.translatable(subtitleKey).withStyle(subtitleColor, ChatFormatting.ITALIC);

        AABB box = this.getBoundingBox().inflate(96.0D);
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, box)) {
            player.sendSystemMessage(chatMsg);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 45, 15));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (this.level().isClientSide) {
            return;
        }

        // 1. Drop 7 to 15 random Level 50 Spell Scrolls
        List<AbstractSpell> allSpells = SpellRegistry.getEnabledSpells();
        if (!allSpells.isEmpty()) {
            int scrollCount = 7 + this.random.nextInt(9); // 7..15
            for (int i = 0; i < scrollCount; i++) {
                AbstractSpell picked = allSpells.get(this.random.nextInt(allSpells.size()));
                ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
                ISpellContainer.createScrollContainer(picked, 50, scroll);
                this.spawnAtLocation(scroll);
            }
        }

        // 2. Drop 5 to 10 Astral Elixirs (10,000,000,000 Spell Power & Max Mana)
        int elixirCount = 5 + this.random.nextInt(6); // 5..10
        this.spawnAtLocation(new ItemStack(ModItems.ASTRAL_ELIXIR.get(), elixirCount));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AsteriaPhase", getPhase());
        tag.putInt("ScaledPlayerCount", this.scaledPlayerCount);
        tag.putBoolean("IntroAnnounced", this.introAnnounced);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AsteriaPhase")) {
            setPhase(tag.getInt("AsteriaPhase"));
        }
        if (tag.contains("ScaledPlayerCount")) {
            this.scaledPlayerCount = Math.max(1, tag.getInt("ScaledPlayerCount"));
        }
        this.introAnnounced = tag.getBoolean("IntroAnnounced");
    }

    // === Custom GeckoLib 4 Controllers matching Asteria's 79-bone hierarchy ===

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (ElementMagicConfig.useIronsSpellsAnimationsForAsteria()) {
            super.registerControllers(controllers);
            controllers.add(new AnimationController<>(this, "expression", 0, this::expressionPredicate));
        } else {
            controllers.add(new AnimationController<>(this, "movement", 4, this::movementPredicate));
            controllers.add(new AnimationController<>(this, "action", 2, this::actionPredicate));
            controllers.add(new AnimationController<>(this, "expression", 0, this::expressionPredicate));
        }
    }

    private PlayState movementPredicate(AnimationState<AsteriaBossEntity> state) {
        if (state.isMoving()) {
            state.getController().setAnimation(ANIM_WALK);
        } else {
            state.getController().setAnimation(ANIM_IDLE);
        }
        return PlayState.CONTINUE;
    }

    private PlayState actionPredicate(AnimationState<AsteriaBossEntity> state) {
        if (getPhaseShiftTicks() > 0) {
            state.getController().setAnimation(ANIM_PHASE_SHIFT);
            return PlayState.CONTINUE;
        }
        if (getCastReleaseTicks() > 0) {
            state.getController().setAnimation(ANIM_CAST_INSTANT);
            return PlayState.CONTINUE;
        }
        if (this.isCasting()) {
            state.getController().setAnimation(ANIM_CAST_LONG);
            return PlayState.CONTINUE;
        }
        return PlayState.STOP;
    }

    private PlayState expressionPredicate(AnimationState<AsteriaBossEntity> state) {
        if (getHurtExprTicks() > 0) {
            state.getController().setAnimation(EXPR_OUCH);
        } else if (getPhaseShiftTicks() > 0) {
            state.getController().setAnimation(EXPR_SPELL);
        } else if (this.isCasting()) {
            state.getController().setAnimation(getPhase() >= 3 ? EXPR_NIGHT : EXPR_CHANT);
        } else if (getPhase() >= 3) {
            state.getController().setAnimation(EXPR_FURY);
        } else if (getPhase() == 2) {
            state.getController().setAnimation(EXPR_FOCUS);
        } else {
            state.getController().setAnimation(EXPR_SERENE);
        }
        return PlayState.CONTINUE;
    }

    @Override
    public boolean shouldBeExtraAnimated() {
        return ElementMagicConfig.useIronsSpellsAnimationsForAsteria();
    }

    @Override
    public boolean shouldPointArmsWhileCasting() {
        return ElementMagicConfig.useIronsSpellsAnimationsForAsteria();
    }

    public static List<AbstractSpell> getElementMagicCombatSpells() {
        if (cachedCombatSpells == null) {
            List<AbstractSpell> list = new ArrayList<>();
            for (RegistryObject<AbstractSpell> reg : ModSpells.SPELLS.getEntries()) {
                if (reg.isPresent()) {
                    AbstractSpell spell = reg.get();
                    String path = spell.getSpellResource().getPath();
                    if (!EXCLUDED_UTILITY_SPELLS.contains(path)) {
                        list.add(spell);
                    }
                }
            }
            cachedCombatSpells = list;
        }
        return cachedCombatSpells;
    }

    /**
     * Continuous Element Magic AI: casts random Element Magic spells nonstop (0 cooldown between casts)
     * at Level 10 (Phase 1), Level 15 (Phase 2), and Level 20 (Phase 3), while strafing around the target.
     */
    private static final class ContinuousElementMagicGoal extends Goal {
        private final AsteriaBossEntity boss;
        private int strafeTime;
        private boolean strafeClockwise;
        private AbstractSpell lastSpell;

        public ContinuousElementMagicGoal(AsteriaBossEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null || !target.isAlive()) {
                return;
            }

            boss.getLookControl().setLookAt(target, 40.0F, 40.0F);

            double distSqr = boss.distanceToSqr(target);
            if (++strafeTime >= 30) {
                if (boss.getRandom().nextFloat() < 0.4F) {
                    strafeClockwise = !strafeClockwise;
                }
                strafeTime = 0;
            }

            // Maintain optimal spellcasting distance (10 to 24 blocks)
            if (distSqr > 24.0D * 24.0D) {
                boss.getNavigation().moveTo(target, 1.15D);
            } else {
                boss.getNavigation().stop();
                float forward = distSqr < 9.0D * 9.0D ? -0.5F : 0.0F;
                float strafe = strafeClockwise ? 0.65F : -0.65F;
                boss.getMoveControl().strafe(forward, strafe);
            }

            // Strictly cast one spell at a time: wait for cast completion, active spell controller, and 3s cooldown
            if (!boss.canStartNextSpell()) {
                return;
            }

            List<AbstractSpell> pool = getElementMagicCombatSpells();
            if (!pool.isEmpty()) {
                AbstractSpell next = pool.get(boss.getRandom().nextInt(pool.size()));
                if (pool.size() > 1 && next == lastSpell) {
                    next = pool.get((pool.indexOf(next) + 1) % pool.size());
                }
                lastSpell = next;
                int spellLevel = boss.getPhaseSpellLevel();
                boss.tryStartSpell(next, spellLevel);
            }
        }
    }
}
