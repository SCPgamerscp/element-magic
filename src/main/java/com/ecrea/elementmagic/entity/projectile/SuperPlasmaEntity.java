package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.particle.ModParticles;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidType;

import java.util.List;

/**
 * 超電離気体（超プラズマ）エンティティ:
 * - 半径25ブロック（直径50ブロック）の固定プラズマ球を20秒間（400 ticks）維持
 * - 半径200ブロック全域から中心へ強い引力で吸い込み（術者・味方は除外）
 * - プラズマ接触（半径25ブロック以内）で0.5秒ごとに継続大ダメージ（Lv1: 100〜Lv10: 1000）＋疫病Lv10をforceAddEffectで付与
 * - 20秒後に地形破壊なしの半径200ブロック大爆発（継続ダメージの10倍）を発生させ、
 *   疫病Lv20・移動速度低下Lv10・スロー(SLOWED)Lv10を1分間（1200 ticks）forceAddEffectで付与
 * - 爆発後25 ticksかけて半径200ブロックの衝撃波フラッシュを描画して消滅
 */
public class SuperPlasmaEntity extends Projectile {
    public static final double PLASMA_RADIUS = 25.0D;
    public static final double PULL_RADIUS = 200.0D;
    public static final double EXPLOSION_RADIUS = 200.0D;
    public static final int ACTIVE_DURATION_TICKS = 20 * 20; // 20 seconds (400 ticks)
    public static final int SHOCKWAVE_DURATION_TICKS = 25;   // 1.25s post-explosion visual wave
    public static final int DEBUFF_DURATION_TICKS = 60 * 20; // 1 minute (1200 ticks)

    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(SuperPlasmaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DETONATED =
            SynchedEntityData.defineId(SuperPlasmaEntity.class, EntityDataSerializers.BOOLEAN);

    private float tickDamage = 100.0F;

    public SuperPlasmaEntity(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public SuperPlasmaEntity(Level level, LivingEntity owner, float tickDamage) {
        this(ModEntities.SUPER_PLASMA.get(), level);
        setOwner(owner);
        this.tickDamage = tickDamage;
    }

    public void setTickDamage(float tickDamage) {
        this.tickDamage = tickDamage;
    }

    public float getTickDamage() {
        return this.tickDamage;
    }

    public int getAge() {
        return this.entityData.get(DATA_AGE);
    }

    public boolean isDetonated() {
        return this.entityData.get(DATA_DETONATED);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_DETONATED, false);
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0D * 512.0D;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    private boolean isAffectedTarget(Entity target) {
        if (!target.isAlive() || target == this) {
            return false;
        }
        Entity owner = getOwner();
        if (owner != null) {
            if (target == owner || owner.isAlliedTo(target) || DamageSources.isFriendlyFireBetween(owner, target)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);

        if (!level().isClientSide) {
            int age = getAge() + 1;
            this.entityData.set(DATA_AGE, age);

            if (age < ACTIVE_DURATION_TICKS) {
                // Continuous high-voltage plasma electric buzzing loop
                if (age % 18 == 1) {
                    level().playSound(null, getX(), getY(), getZ(),
                            SoundRegistry.ELECTROCUTE_LOOP.get(), SoundSource.HOSTILE, 5.5F,
                            0.72F + random.nextFloat() * 0.16F);
                }
                // Deep magnetic-gravity hum underneath the electric buzz
                if (age % 36 == 1) {
                    level().playSound(null, getX(), getY(), getZ(),
                            SoundRegistry.BLACK_HOLE_LOOP.get(), SoundSource.HOSTILE, 3.0F, 1.25F);
                }
                // Crackling plasma arc zaps
                if (age % 11 == 0) {
                    level().playSound(null, getX(), getY(), getZ(),
                            SoundRegistry.CHAIN_LIGHTNING_CHAIN.get(), SoundSource.HOSTILE, 4.2F,
                            0.85F + random.nextFloat() * 0.45F);
                }
                // Occasional heavy corona discharge crack
                if (age % 27 == 5) {
                    level().playSound(null, getX(), getY(), getZ(),
                            SoundRegistry.SMALL_LIGHTNING_STRIKE.get(), SoundSource.HOSTILE, 4.5F,
                            0.80F + random.nextFloat() * 0.35F);
                }
                // Rising high-voltage overload whine 2 seconds before detonation
                if (age == ACTIVE_DURATION_TICKS - 40) {
                    level().playSound(null, getX(), getY(), getZ(),
                            SoundRegistry.SHOCKWAVE_PREPARE.get(), SoundSource.HOSTILE, 8.0F, 0.85F);
                }

                // Strong gravitational pull across the entire 200-block radius
                applyGravityPull();

                // Plasma contact damage + Blight Lv10 every 10 ticks (0.5s) within 25-block radius
                if (age % 10 == 0) {
                    applyPlasmaContactDamage();
                }
            } else if (age == ACTIVE_DURATION_TICKS && !isDetonated()) {
                this.entityData.set(DATA_DETONATED, true);
                detonateMegaExplosion();
            } else if (age >= ACTIVE_DURATION_TICKS + SHOCKWAVE_DURATION_TICKS) {
                discard();
            }
        } else {
            spawnClientParticles();
        }
    }

    private void applyGravityPull() {
        Vec3 center = this.position();
        AABB pullBox = new AABB(
                center.x - PULL_RADIUS, center.y - PULL_RADIUS, center.z - PULL_RADIUS,
                center.x + PULL_RADIUS, center.y + PULL_RADIUS, center.z + PULL_RADIUS
        );
        double pullRadiusSq = PULL_RADIUS * PULL_RADIUS;

        List<LivingEntity> entities = level().getEntitiesOfClass(LivingEntity.class, pullBox);
        for (LivingEntity target : entities) {
            if (!isAffectedTarget(target)) {
                continue;
            }
            Vec3 toCenter = center.subtract(target.getBoundingBox().getCenter());
            double distSq = toCenter.lengthSqr();
            if (distSq <= 1.0D || distSq > pullRadiusSq) {
                continue;
            }
            double dist = Math.sqrt(distSq);
            double strength = 0.22D + 0.55D * (1.0D - dist / PULL_RADIUS);
            Vec3 pullVec = toCenter.scale(strength / dist);
            Vec3 nextVel = target.getDeltaMovement().scale(0.85D).add(pullVec);
            if (nextVel.lengthSqr() > 4.0D) {
                nextVel = nextVel.normalize().scale(2.0D);
            }
            target.setDeltaMovement(nextVel);
            target.hurtMarked = true;
            target.fallDistance = 0.0F;
        }
    }

    private void applyPlasmaContactDamage() {
        Vec3 center = this.position();
        AABB contactBox = new AABB(
                center.x - PLASMA_RADIUS, center.y - PLASMA_RADIUS, center.z - PLASMA_RADIUS,
                center.x + PLASMA_RADIUS, center.y + PLASMA_RADIUS, center.z + PLASMA_RADIUS
        );
        double radiusSq = PLASMA_RADIUS * PLASMA_RADIUS;
        Entity owner = getOwner();
        DamageSource damageSource = ModSpells.SUPER_PLASMA.get().getDamageSource(this, owner);

        List<LivingEntity> targets = level().getEntitiesOfClass(LivingEntity.class, contactBox);
        boolean hitAny = false;
        for (LivingEntity target : targets) {
            if (!isAffectedTarget(target)) {
                continue;
            }
            double distSq = target.getBoundingBox().getCenter().distanceToSqr(center);
            if (distSq > radiusSq) {
                continue;
            }

            dealSpellDamage(target, this.tickDamage, damageSource);
            hitAny = true;

            // Blight Level 10 (amplifier 9) via forceAddEffect so modded bosses also receive it
            target.forceAddEffect(new MobEffectInstance(
                    MobEffectRegistry.BLIGHT.get(), 100, 9, false, true, true
            ), owner);
        }

        if (hitAny) {
            level().playSound(null, center.x, center.y, center.z,
                    SoundRegistry.LIGHTNING_CAST.get(), SoundSource.HOSTILE, 3.5F,
                    1.05F + random.nextFloat() * 0.3F);
        }
    }

    private void detonateMegaExplosion() {
        Vec3 center = this.position();
        Entity owner = getOwner();
        DamageSource damageSource = ModSpells.SUPER_PLASMA.get().getDamageSource(this, owner);
        float explosionDamage = this.tickDamage * 10.0F;

        // Massive layered electromagnetic plasma detonation audio (no block destruction)
        level().playSound(null, center.x, center.y, center.z,
                SoundRegistry.SHOCKWAVE_CAST.get(), SoundSource.HOSTILE, 14.0F, 0.65F);
        level().playSound(null, center.x, center.y, center.z,
                SoundRegistry.SPEAR_CHANNELING_STRIKE.get(), SoundSource.HOSTILE, 12.0F, 0.75F);
        level().playSound(null, center.x, center.y, center.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 14.0F, 0.70F);
        level().playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 12.0F, 0.55F);

        AABB blastBox = new AABB(
                center.x - EXPLOSION_RADIUS, center.y - EXPLOSION_RADIUS, center.z - EXPLOSION_RADIUS,
                center.x + EXPLOSION_RADIUS, center.y + EXPLOSION_RADIUS, center.z + EXPLOSION_RADIUS
        );
        double radiusSq = EXPLOSION_RADIUS * EXPLOSION_RADIUS;

        List<LivingEntity> targets = level().getEntitiesOfClass(LivingEntity.class, blastBox);
        for (LivingEntity target : targets) {
            if (!isAffectedTarget(target)) {
                continue;
            }
            if (target.getBoundingBox().getCenter().distanceToSqr(center) > radiusSq) {
                continue;
            }

            // 10x continuous damage (Lv1: 1,000 -> Lv10: 10,000)
            dealSpellDamage(target, explosionDamage, damageSource);

            // Force-apply Blight Lv20 (amp 19), Movement Slowdown Lv10 (amp 9), and Iron's Spells Slowed Lv10 (amp 9) for 1 minute
            target.forceAddEffect(new MobEffectInstance(
                    MobEffectRegistry.BLIGHT.get(), DEBUFF_DURATION_TICKS, 19, false, true, true
            ), owner);
            target.forceAddEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN, DEBUFF_DURATION_TICKS, 9, false, true, true
            ), owner);
            target.forceAddEffect(new MobEffectInstance(
                    MobEffectRegistry.SLOWED.get(), DEBUFF_DURATION_TICKS, 9, false, true, true
            ), owner);
        }

        if (level() instanceof ServerLevel serverLevel) {
            for (int i = 0; i < 60; i++) {
                double theta = random.nextDouble() * Math.PI * 2.0D;
                double phi = Math.acos(2.0D * random.nextDouble() - 1.0D);
                double dx = Math.sin(phi) * Math.cos(theta);
                double dy = Math.cos(phi);
                double dz = Math.sin(phi) * Math.sin(theta);
                serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(),
                        center.x + dx * 12.0D, center.y + dy * 12.0D, center.z + dz * 12.0D,
                        2, 1.5D, 1.5D, 1.5D, 1.8D);
            }
        }
    }

    private void dealSpellDamage(LivingEntity target, float amount, DamageSource source) {
        DamageSources.ignoreNextKnockback(target);
        target.invulnerableTime = 0;
        if (target instanceof EnderDragon dragon) {
            dragon.hurt(dragon.head, source, amount);
        } else {
            DamageSources.applyDamage(target, amount, source);
        }
        target.invulnerableTime = 0;
    }

    private void spawnClientParticles() {
        Vec3 center = this.position();
        if (!isDetonated()) {
            for (int i = 0; i < 14; i++) {
                double theta = random.nextDouble() * Math.PI * 2.0D;
                double phi = Math.acos(2.0D * random.nextDouble() - 1.0D);
                double r = PLASMA_RADIUS * (0.92D + random.nextDouble() * 0.25D);
                double x = center.x + r * Math.sin(phi) * Math.cos(theta);
                double y = center.y + r * Math.cos(phi);
                double z = center.z + r * Math.sin(phi) * Math.sin(theta);
                level().addParticle(ModParticles.RAILGUN_SPARK.get(), true,
                        x, y, z,
                        (center.x - x) * 0.03D, (center.y - y) * 0.03D, (center.z - z) * 0.03D);
            }
            if (tickCount % 3 == 0) {
                for (int i = 0; i < 6; i++) {
                    double theta = random.nextDouble() * Math.PI * 2.0D;
                    double phi = Math.acos(2.0D * random.nextDouble() - 1.0D);
                    double r = PLASMA_RADIUS + 15.0D + random.nextDouble() * 35.0D;
                    double x = center.x + r * Math.sin(phi) * Math.cos(theta);
                    double y = center.y + r * Math.cos(phi);
                    double z = center.z + r * Math.sin(phi) * Math.sin(theta);
                    level().addParticle(ModParticles.RAILGUN_BEAM_NODE.get(), true,
                            x, y, z,
                            (center.x - x) * 0.05D, (center.y - y) * 0.05D, (center.z - z) * 0.05D);
                }
            }
        } else {
            int postAge = Math.max(0, getAge() - ACTIVE_DURATION_TICKS);
            double progress = Math.min(1.0D, postAge / (double) SHOCKWAVE_DURATION_TICKS);
            double waveR = PLASMA_RADIUS + (EXPLOSION_RADIUS - PLASMA_RADIUS) * progress;
            for (int i = 0; i < 20; i++) {
                double theta = random.nextDouble() * Math.PI * 2.0D;
                double phi = Math.acos(2.0D * random.nextDouble() - 1.0D);
                double dx = Math.sin(phi) * Math.cos(theta);
                double dy = Math.cos(phi);
                double dz = Math.sin(phi) * Math.sin(theta);
                level().addParticle(ModParticles.RAILGUN_SPARK.get(), true,
                        center.x + dx * waveR, center.y + dy * waveR, center.z + dz * waveR,
                        dx * 1.2D, dy * 1.2D, dz * 1.2D);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putFloat("TickDamage", this.tickDamage);
        compound.putInt("Age", getAge());
        compound.putBoolean("Detonated", isDetonated());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("TickDamage")) {
            this.tickDamage = compound.getFloat("TickDamage");
        }
        this.entityData.set(DATA_AGE, compound.getInt("Age"));
        this.entityData.set(DATA_DETONATED, compound.getBoolean("Detonated"));
    }
}
