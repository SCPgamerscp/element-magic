package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.effect.ModMobEffects;
import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.event.HellBurnHandler;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.mobs.MagicSummon;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.*;

/**
 * 地獄の領域展開 (Hell Domain Expansion)
 * - 100-block radius dome barrier lasting 3 minutes (3600 ticks)
 * - Zero terrain destruction; expressed purely through Scorch/Magma Bomb particles & visual dome
 * - Deals 5x Fireball Fire Magic damage every second to enemies inside (i-frame bypass + multipart boss support)
 * - Applies Heat Surge's REND effect at Level 20 (amp 19) for 5 minutes (6000 ticks)
 * - Grants caster Strength X, Speed X, Resistance IV, Regeneration V while inside
 * - Excludes caster, allies, and summoned mobs; free entry/exit
 */
public class HellDomainEntity extends Entity {
    public static final float DOMAIN_RADIUS = 100.0F;
    public static final int DOMAIN_DURATION = 3 * 60 * 20; // 3 minutes (3600 ticks)
    public static final int REND_DURATION = 5 * 60 * 20;   // 5 minutes (6000 ticks)
    public static final int REND_AMPLIFIER = 19;           // Level 20
    public static final int HELL_BURN_DURATION = 10 * 60 * 20; // 10 minutes (12000 ticks)

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(HellDomainEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(HellDomainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(HellDomainEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private LivingEntity cachedOwner;
    private float damage = 50.0F;
    private int spellLevel = 1;

    public HellDomainEntity(EntityType<? extends HellDomainEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public HellDomainEntity(Level level, LivingEntity owner, float damage, int spellLevel) {
        this(ModEntities.HELL_DOMAIN.get(), level);
        this.ownerUuid = owner.getUUID();
        this.cachedOwner = owner;
        this.damage = damage;
        this.spellLevel = Math.max(1, spellLevel);
        this.setPos(owner.getX(), owner.getY(), owner.getZ());
        this.setRadius(DOMAIN_RADIUS);
        this.setDuration(DOMAIN_DURATION);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RADIUS, DOMAIN_RADIUS);
        this.entityData.define(DATA_DURATION, DOMAIN_DURATION);
        this.entityData.define(DATA_AGE, 0);
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float radius) {
        this.entityData.set(DATA_RADIUS, radius);
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDuration(int duration) {
        this.entityData.set(DATA_DURATION, duration);
    }

    public int getAge() {
        return this.entityData.get(DATA_AGE);
    }

    public void setAge(int age) {
        this.entityData.set(DATA_AGE, age);
    }

    @Nullable
    public LivingEntity getOwner() {
        if (this.cachedOwner != null && !this.cachedOwner.isRemoved()) {
            return this.cachedOwner;
        }
        if (this.ownerUuid != null && this.level() instanceof ServerLevel serverLevel) {
            Entity e = serverLevel.getEntity(this.ownerUuid);
            if (e instanceof LivingEntity living) {
                this.cachedOwner = living;
                return living;
            }
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        int age = getAge() + 1;
        setAge(age);

        if (age >= getDuration()) {
            if (!level().isClientSide) {
                discard();
            }
            return;
        }

        if (level().isClientSide) {
            spawnClientHellParticles(age);
            return;
        }

        LivingEntity owner = getOwner();
        float radius = getRadius();

        // Refresh caster buffs every 10 ticks while inside the domain
        if (owner != null && owner.isAlive() && age % 10 == 1 && isInsideDome(owner.position(), radius)) {
            applyCasterBuffs(owner);
        }

        // Every 20 ticks (1 second): strike all enemies inside the 100-block dome
        if (age % 20 == 1) {
            dealDomainPulse((ServerLevel) level(), owner, radius);
        }
    }

    public static void applyCasterBuffs(LivingEntity caster) {
        int refresh = 45;
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, refresh, 9, true, false, true));      // Strength 10
        caster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, refresh, 9, true, false, true));    // Speed 10
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, refresh, 3, true, false, true)); // Resistance 4
        caster.addEffect(new MobEffectInstance(MobEffects.REGENERATION, refresh, 4, true, false, true));      // Regeneration 5
    }

    private void dealDomainPulse(ServerLevel serverLevel, @Nullable LivingEntity owner, float radius) {
        AABB box = new AABB(
                getX() - radius, getY() - 25.0D, getZ() - radius,
                getX() + radius, getY() + radius, getZ() + radius
        );

        DamageSource fireMagicSource = ModSpells.HELL_DOMAIN_EXPANSION.get().getDamageSource(this, owner);
        List<Entity> candidates = serverLevel.getEntities(this, box, e -> e != null && e.isAlive());

        Set<LivingEntity> targets = new LinkedHashSet<>();
        for (Entity raw : candidates) {
            if (!isInsideDome(raw.position(), radius)) {
                continue;
            }
            LivingEntity resolved = resolveLivingTarget(raw);
            if (resolved == null || !resolved.isAlive() || isProtectedAlly(owner, resolved)) {
                continue;
            }
            targets.add(resolved);
        }

        for (LivingEntity target : targets) {
            // Bypass invulnerability frames for bosses & rapid hits
            target.invulnerableTime = 0;

            boolean hit;
            if (target instanceof EnderDragon dragon) {
                hit = dragon.hurt(dragon.head, fireMagicSource, this.damage);
            } else {
                hit = DamageSources.applyDamage(target, this.damage, fireMagicSource);
                if (!hit) {
                    target.invulnerableTime = 0;
                    hit = target.hurt(fireMagicSource, this.damage);
                }
            }

            // Force-apply Heat Surge's REND effect at Level 20 (amp 19) for 5 minutes (6000 ticks)
            target.forceAddEffect(new MobEffectInstance(
                    MobEffectRegistry.REND.get(),
                    REND_DURATION,
                    REND_AMPLIFIER,
                    false,
                    true,
                    true
            ), owner != null ? owner : this);

            // Force-ignite for 2147483647 ticks (Integer.MAX_VALUE) and apply Hell Burn (10 min, spell level scaling)
            target.setRemainingFireTicks(Integer.MAX_VALUE);
            if (owner != null) {
                target.getPersistentData().putUUID(HellBurnHandler.OWNER_TAG, owner.getUUID());
            }
            target.forceAddEffect(new MobEffectInstance(
                    ModMobEffects.HELL_BURN.get(),
                    HELL_BURN_DURATION,
                    Math.max(0, this.spellLevel - 1),
                    false,
                    true,
                    true
            ), owner != null ? owner : this);

            // Scorch & Magma Bomb hit burst particles on target
            double tx = target.getX();
            double ty = target.getY() + target.getBbHeight() * 0.5D;
            double tz = target.getZ();
            serverLevel.sendParticles(ParticleHelper.FIRE, tx, ty, tz, 30, 0.55D, 0.65D, 0.55D, 0.08D);
            serverLevel.sendParticles(ParticleTypes.LAVA, tx, ty, tz, 15, 0.45D, 0.5D, 0.45D, 0.06D);
            serverLevel.sendParticles(ParticleHelper.EMBERS, tx, ty, tz, 25, 0.55D, 0.6D, 0.55D, 0.1D);
        }
    }

    @Nullable
    private static LivingEntity resolveLivingTarget(Entity raw) {
        if (raw instanceof LivingEntity living) {
            return living;
        }
        if (raw instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parentLiving) {
            return parentLiving;
        }
        return null;
    }

    private boolean isProtectedAlly(@Nullable LivingEntity owner, LivingEntity target) {
        if (owner == null) {
            return false;
        }
        if (target == owner) {
            return true;
        }
        if (target.isAlliedTo(owner) || owner.isAlliedTo(target)) {
            return true;
        }
        if (target instanceof OwnableEntity ownable && owner.getUUID().equals(ownable.getOwnerUUID())) {
            return true;
        }
        if (target instanceof TamableAnimal tamable && tamable.isOwnedBy(owner)) {
            return true;
        }
        if (target instanceof MagicSummon summon && summon.getSummoner() == owner) {
            return true;
        }
        if (owner instanceof Player && target instanceof Player) {
            MinecraftServer server = owner.level().getServer();
            if (server != null && !server.isPvpAllowed()) {
                return true;
            }
        }
        return false;
    }

    public boolean isInsideDome(Vec3 pos, float radius) {
        double dx = pos.x - getX();
        double dy = pos.y - getY();
        double dz = pos.z - getZ();
        if (dy < -25.0D) {
            return false;
        }
        double effectiveY = Math.max(0.0D, dy);
        return (dx * dx + effectiveY * effectiveY + dz * dz) <= (double) radius * (double) radius;
    }

    /**
     * Client-side Scorch & Magma Bomb particle hellscape (zero network traffic, zero block changes).
     */
    private void spawnClientHellParticles(int age) {
        float radius = getRadius();
        Player viewer = level().getNearestPlayer(this, radius + 40.0D);
        if (viewer == null) {
            return;
        }
        Vec3 playerPos = viewer.position();
        double distFromCenter = playerPos.distanceTo(this.position());
        if (distFromCenter > radius + 40.0D) {
            return;
        }

        // 1. Local hellscape ambience around the viewer (Scorch FIRE/EMBERS + Magma Bomb LAVA/FIERY_SMOKE)
        if (isInsideDome(playerPos, radius + 8.0F)) {
            for (int i = 0; i < 70; i++) {
                double ox = (random.nextDouble() - 0.5D) * 44.0D;
                double oz = (random.nextDouble() - 0.5D) * 44.0D;
                double oy = (random.nextDouble() - 0.3D) * 14.0D;
                double px = playerPos.x + ox;
                double py = playerPos.y + oy;
                double pz = playerPos.z + oz;
                if (!isInsideDome(new Vec3(px, py, pz), radius)) {
                    continue;
                }
                int pick = random.nextInt(5);
                if (pick == 0) {
                    level().addParticle(ParticleHelper.FIRE, px, py, pz, 0.0D, 0.08D + random.nextDouble() * 0.06D, 0.0D);
                } else if (pick == 1) {
                    level().addParticle(ParticleHelper.EMBERS, px, py, pz, (random.nextDouble() - 0.5D) * 0.06D, 0.12D, (random.nextDouble() - 0.5D) * 0.06D);
                } else if (pick == 2) {
                    level().addParticle(ParticleTypes.LAVA, px, py, pz, 0.0D, 0.04D, 0.0D);
                } else if (pick == 3) {
                    level().addParticle(ParticleHelper.FIERY_SMOKE, px, py, pz, 0.0D, 0.05D, 0.0D);
                } else {
                    level().addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.06D, 0.0D);
                }
            }
        }

        // 2. Dome barrier perimeter & fiery hemisphere shell particles
        for (int i = 0; i < 90; i++) {
            double theta = random.nextDouble() * Math.PI * 2.0D;
            double phi = random.nextDouble() * (Math.PI * 0.5D);
            double sinPhi = Math.sin(phi);
            double cosPhi = Math.cos(phi);
            double bx = getX() + radius * cosPhi * Math.cos(theta);
            double by = getY() + radius * sinPhi;
            double bz = getZ() + radius * cosPhi * Math.sin(theta);
            if (i % 3 == 0) {
                level().addParticle(ParticleHelper.FIRE, true, bx, by, bz, 0.0D, 0.15D, 0.0D);
            } else if (i % 3 == 1) {
                level().addParticle(ParticleHelper.EMBERS, true, bx, by, bz, 0.0D, 0.1D, 0.0D);
            } else {
                level().addParticle(ParticleTypes.FLAME, true, bx, by, bz, 0.0D, 0.08D, 0.0D);
            }
        }

        // 3. Ground perimeter fire ring rotating around the 100-block edge
        double baseAngle = (age * 0.04D) % (Math.PI * 2.0D);
        for (int k = 0; k < 40; k++) {
            double ang = baseAngle + (Math.PI * 2.0D * k) / 40.0D;
            double rx = getX() + Math.cos(ang) * radius;
            double rz = getZ() + Math.sin(ang) * radius;
            level().addParticle(ParticleHelper.FIRE, true, rx, getY() + 0.5D, rz, 0.0D, 0.25D, 0.0D);
            level().addParticle(ParticleTypes.LAVA, true, rx, getY() + 1.0D, rz, 0.0D, 0.1D, 0.0D);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
        this.damage = tag.getFloat("Damage");
        if (tag.contains("SpellLevel")) {
            this.spellLevel = Math.max(1, tag.getInt("SpellLevel"));
        }
        if (tag.contains("Radius")) {
            setRadius(tag.getFloat("Radius"));
        }
        if (tag.contains("Duration")) {
            setDuration(tag.getInt("Duration"));
        }
        if (tag.contains("Age")) {
            setAge(tag.getInt("Age"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
        tag.putFloat("Damage", this.damage);
        tag.putInt("SpellLevel", this.spellLevel);
        tag.putFloat("Radius", getRadius());
        tag.putInt("Duration", getDuration());
        tag.putInt("Age", getAge());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSqr) {
        return distSqr < 260.0D * 260.0D;
    }
}
