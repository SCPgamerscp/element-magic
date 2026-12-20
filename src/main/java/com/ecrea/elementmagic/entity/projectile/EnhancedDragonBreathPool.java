package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import io.redspace.ironsspellbooks.api.entity.NoKnockbackProjectile;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidType;

import java.util.List;

/**
 * Enhanced Dragon Breath Pool:
 * - Radius 32 blocks (64-block diameter) circular AoE
 * - Bypasses invulnerability frames (invulnerableTime = 0) so overlapping pools stack full damage
 * - Long-range force-rendered DRAGON_BREATH particles
 */
public class EnhancedDragonBreathPool extends Projectile implements NoKnockbackProjectile {
    public static final float DEFAULT_RADIUS = 32.0F;

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(EnhancedDragonBreathPool.class, EntityDataSerializers.FLOAT);

    private float damage = 5.25F;
    private int duration = 200; // 10 seconds
    private int reapplicationDelay = 10; // hits every 0.5s per pool
    private float radiusPerTick = -0.05F; // applied every 5 ticks -> stays massive for full duration
    private DamageSource damageSource;

    public EnhancedDragonBreathPool(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public EnhancedDragonBreathPool(Level level) {
        this(ModEntities.ENHANCED_DRAGON_BREATH_POOL.get(), level);
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public float getDamage() {
        return this.damage;
    }

    public void setRadius(float radius) {
        if (!this.level().isClientSide) {
            this.entityData.set(DATA_RADIUS, Mth.clamp(radius, 0.0F, DEFAULT_RADIUS));
        }
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setDuration(int duration) {
        if (!this.level().isClientSide) {
            this.duration = duration;
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RADIUS, DEFAULT_RADIUS);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (DATA_RADIUS.equals(key)) {
            this.refreshDimensions();
            if (getRadius() < 0.2F) {
                this.discard();
            }
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(this.getRadius() * 2.0F, 1.0F);
    }

    @Override
    public void refreshDimensions() {
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        super.refreshDimensions();
        this.setPos(x, y, z);
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return false;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.tickCount > this.duration) {
            discard();
            return;
        }

        if (!this.level().isClientSide) {
            if (this.tickCount % this.reapplicationDelay == 1) {
                checkHits();
            }
            if (this.tickCount % 5 == 0) {
                float nextRadius = getRadius() + this.radiusPerTick;
                if (nextRadius < 0.2F) {
                    discard();
                    return;
                }
                setRadius(nextRadius);
            }
        } else {
            spawnAmbientParticles();
        }
    }

    private void checkHits() {
        float radius = getRadius();
        double radiusSqr = (double) radius * (double) radius;
        AABB box = new AABB(
                getX() - radius, getY() - 4.0D, getZ() - radius,
                getX() + radius, getY() + 6.0D, getZ() + radius
        );

        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, box);
        Entity owner = getOwner();

        for (LivingEntity target : targets) {
            if (!target.isAlive() || target == owner) {
                continue;
            }
            if (owner != null && (owner.isAlliedTo(target) || DamageSources.isFriendlyFireBetween(owner, target))) {
                continue;
            }

            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            if (dx * dx + dz * dz <= radiusSqr) {
                applyEffect(target);
            }
        }
    }

    private void applyEffect(LivingEntity target) {
        if (this.damageSource == null) {
            this.damageSource = new DamageSource(
                    DamageSources.getHolderFromResource(target, ISSDamageTypes.DRAGON_BREATH_POOL),
                    this,
                    getOwner()
            );
        }
        DamageSources.ignoreNextKnockback(target);
        // Bypass invulnerability frames so stacked overlapping pools all deal full damage
        target.invulnerableTime = 0;
        target.hurt(this.damageSource, this.damage);
        target.invulnerableTime = 0;
    }

    private void spawnAmbientParticles() {
        float r = getRadius();
        if (r <= 0.1F) {
            return;
        }

        int count = 24;
        for (int i = 0; i < count; i++) {
            // Mix interior fill and outer ring emphasis so the 32-block radius is clearly visible
            double dist = (i < 6)
                    ? r * (0.92D + this.random.nextDouble() * 0.08D)
                    : r * Math.sqrt(this.random.nextDouble());
            double theta = this.random.nextDouble() * Math.PI * 2.0D;
            double px = getX() + dist * Math.cos(theta);
            double py = getY() + 0.2D + this.random.nextDouble() * 0.45D;
            double pz = getZ() + dist * Math.sin(theta);

            double vx = (this.random.nextDouble() - 0.5D) * 0.06D;
            double vy = 0.02D + this.random.nextDouble() * 0.04D;
            double vz = (this.random.nextDouble() - 0.5D) * 0.06D;

            this.level().addParticle(ParticleTypes.DRAGON_BREATH, true, px, py, pz, vx, vy, vz);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("Age", this.tickCount);
        compound.putInt("Duration", this.duration);
        compound.putInt("ReapplicationDelay", this.reapplicationDelay);
        compound.putFloat("RadiusPerTick", this.radiusPerTick);
        compound.putFloat("Radius", this.getRadius());
        compound.putFloat("Damage", this.damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.tickCount = compound.getInt("Age");
        if (compound.getInt("Duration") > 0) {
            this.duration = compound.getInt("Duration");
        }
        if (compound.getInt("ReapplicationDelay") > 0) {
            this.reapplicationDelay = compound.getInt("ReapplicationDelay");
        }
        if (compound.contains("RadiusPerTick")) {
            this.radiusPerTick = compound.getFloat("RadiusPerTick");
        }
        if (compound.getFloat("Radius") > 0.0F) {
            this.setRadius(compound.getFloat("Radius"));
        }
        this.damage = compound.getFloat("Damage");
    }
}
