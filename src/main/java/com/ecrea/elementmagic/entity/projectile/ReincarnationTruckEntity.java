package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.sound.ModSounds;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.fluids.FluidType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 転生トラック (Reincarnation Truck) エンティティ:
 * - サイズ: 幅 3.0 × 高さ 3.5 × 長さ 8.0 ブロックの日本の大型箱型トラック
 * - 速度: 1.2 blocks/tick（ライトニングボール 0.6 の2倍）で一直線に突進
 * - 地形: 地形破壊なし。1〜2ブロックの段差は馬のように乗り越え、それ以上の壁はすり抜けて突進
 * - 貫通: 何体でも轢きながら貫通、無敵時間無視＆PartEntity/ボス対応、超強力ノックバック
 * - 演出: 目の前の魔法陣から出現＋衝突時＆消滅時に「転生フラッシュ」発生
 */
public class ReincarnationTruckEntity extends Projectile {
    public static final double TRUCK_SPEED = 1.2D; // 2x BallLightning (0.6)
    public static final double TRUCK_WIDTH = 3.0D;
    public static final double TRUCK_HEIGHT = 3.5D;
    public static final double TRUCK_LENGTH = 8.0D;
    public static final int MAX_LIFETIME_TICKS = 75; // ~90 blocks travel distance
    public static final int PORTAL_DURATION_TICKS = 34;

    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPAWN_X =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPAWN_Y =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPAWN_Z =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FLASH_TICKS =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(ReincarnationTruckEntity.class, EntityDataSerializers.INT);

    private float damage = 70.0F;
    private final Set<Integer> hitEntityIds = new HashSet<>();

    public ReincarnationTruckEntity(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public ReincarnationTruckEntity(Level level, LivingEntity owner, Vec3 spawnPos, Vec3 direction, float damage) {
        this(ModEntities.REINCARNATION_TRUCK.get(), level);
        setOwner(owner);
        this.damage = damage;

        Vec3 dir = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : new Vec3(0, 0, 1);
        this.entityData.set(DATA_DIR_X, (float) dir.x);
        this.entityData.set(DATA_DIR_Y, (float) dir.y);
        this.entityData.set(DATA_DIR_Z, (float) dir.z);
        this.entityData.set(DATA_SPAWN_X, (float) spawnPos.x);
        this.entityData.set(DATA_SPAWN_Y, (float) spawnPos.y);
        this.entityData.set(DATA_SPAWN_Z, (float) spawnPos.z);

        setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        updateOrientationFromDir(dir);
    }

    private void updateOrientationFromDir(Vec3 dir) {
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float yaw = (float) (Mth.atan2(dir.x, dir.z) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(dir.y, horiz) * (180.0D / Math.PI));
        setYRot(yaw);
        setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    public Vec3 getTravelDir() {
        Vec3 d = new Vec3(
                this.entityData.get(DATA_DIR_X),
                this.entityData.get(DATA_DIR_Y),
                this.entityData.get(DATA_DIR_Z)
        );
        return d.lengthSqr() > 1.0E-6D ? d.normalize() : new Vec3(0, 0, 1);
    }

    public Vec3 getPortalOrigin() {
        return new Vec3(
                this.entityData.get(DATA_SPAWN_X),
                this.entityData.get(DATA_SPAWN_Y),
                this.entityData.get(DATA_SPAWN_Z)
        );
    }

    public int getFlashTicks() {
        return this.entityData.get(DATA_FLASH_TICKS);
    }

    public int getAge() {
        return this.entityData.get(DATA_AGE);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_DIR_X, 0.0F);
        this.entityData.define(DATA_DIR_Y, 0.0F);
        this.entityData.define(DATA_DIR_Z, 1.0F);
        this.entityData.define(DATA_SPAWN_X, 0.0F);
        this.entityData.define(DATA_SPAWN_Y, 0.0F);
        this.entityData.define(DATA_SPAWN_Z, 0.0F);
        this.entityData.define(DATA_FLASH_TICKS, 0);
        this.entityData.define(DATA_AGE, 0);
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
        return distance < 256.0D * 256.0D;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    private boolean isAffectedTarget(LivingEntity target) {
        if (!target.isAlive()) {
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

        Vec3 dir = getTravelDir();
        updateOrientationFromDir(dir);

        // Move straight at 2x BallLightning speed (1.2 blocks/tick)
        Vec3 nextPos = this.position().add(dir.scale(TRUCK_SPEED));

        // Horse-like step-up for 1-2 block terrain when driving mostly horizontally;
        // taller walls (>2 blocks) are phased right through with zero block destruction.
        if (Math.abs(dir.y) < 0.25D) {
            double frontX = nextPos.x + dir.x * (TRUCK_LENGTH * 0.45D);
            double frontZ = nextPos.z + dir.z * (TRUCK_LENGTH * 0.45D);
            int baseY = Mth.floor(nextPos.y);
            BlockPos frontFeet = BlockPos.containing(frontX, baseY, frontZ);
            if (!level().getBlockState(frontFeet).getCollisionShape(level(), frontFeet).isEmpty()) {
                // Check if stepping up 1 or 2 blocks clears the obstacle
                BlockPos up1 = frontFeet.above(1);
                BlockPos up2 = frontFeet.above(2);
                if (level().getBlockState(up1).getCollisionShape(level(), up1).isEmpty()) {
                    nextPos = new Vec3(nextPos.x, Math.max(nextPos.y, baseY + 1.0D), nextPos.z);
                } else if (level().getBlockState(up2).getCollisionShape(level(), up2).isEmpty()) {
                    nextPos = new Vec3(nextPos.x, Math.max(nextPos.y, baseY + 2.0D), nextPos.z);
                }
                // Otherwise it's a tall wall: phase straight through without stopping or breaking blocks!
            }
        }

        setPos(nextPos.x, nextPos.y, nextPos.z);
        this.setDeltaMovement(dir.scale(TRUCK_SPEED));

        if (!level().isClientSide) {
            int age = getAge() + 1;
            this.entityData.set(DATA_AGE, age);

            int flash = getFlashTicks();
            if (flash > 0) {
                this.entityData.set(DATA_FLASH_TICKS, flash - 1);
            }

            // Check collisions along the truck's 3.0 x 3.5 x 8.0 body
            checkTruckCollisions(dir);

            if (age >= MAX_LIFETIME_TICKS) {
                // Final reincarnation flash on vanish
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1.7D, getZ(), 1, 0, 0, 0, 0);
                    serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.7D, getZ(), 32, 2.0D, 1.5D, 2.0D, 0.25D);
                }
                discard();
            }
        } else {
            spawnClientEffects(dir);
        }
    }

    private void checkTruckCollisions(Vec3 dir) {
        double halfLen = TRUCK_LENGTH * 0.5D;
        double halfW = TRUCK_WIDTH * 0.5D;
        double searchR = halfLen + 2.0D;

        AABB broadBox = new AABB(
                getX() - searchR, getY() - 1.0D, getZ() - searchR,
                getX() + searchR, getY() + TRUCK_HEIGHT + 1.5D, getZ() + searchR
        );

        Vec3 horizForward = new Vec3(dir.x, 0.0D, dir.z);
        if (horizForward.lengthSqr() < 1.0E-4D) {
            horizForward = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            horizForward = horizForward.normalize();
        }
        Vec3 right = new Vec3(-horizForward.z, 0.0D, horizForward.x);

        Entity owner = getOwner();
        DamageSource damageSource = ModSpells.REINCARNATION_TRUCK.get().getDamageSource(this, owner);

        List<Entity> candidates = level().getEntities(this, broadBox, Entity::isAlive);
        for (Entity raw : candidates) {
            LivingEntity target = null;
            if (raw instanceof LivingEntity living) {
                target = living;
            } else if (raw instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parentLiving) {
                target = parentLiving;
            }
            if (target == null || !isAffectedTarget(target)) {
                continue;
            }
            if (this.hitEntityIds.contains(target.getId())) {
                continue;
            }

            // Oriented box check along the 8-block truck length and 3-block width
            Vec3 rel = raw.getBoundingBox().getCenter().subtract(this.position());
            double along = rel.dot(horizForward);
            double across = Math.abs(rel.dot(right));
            double dy = rel.y;

            double entityPad = Math.max(raw.getBbWidth() * 0.5D, 0.6D);
            if (Math.abs(along) <= halfLen + entityPad
                    && across <= halfW + entityPad
                    && dy >= -1.0D && dy <= TRUCK_HEIGHT + raw.getBbHeight() * 0.5D + 0.6D) {
                this.hitEntityIds.add(target.getId());
                hitTargetWithTruck(target, dir, damageSource);
            }
        }
    }

    private void hitTargetWithTruck(LivingEntity target, Vec3 dir, DamageSource damageSource) {
        // Bypass invulnerability frames & support multipart bosses like EnderDragon
        target.invulnerableTime = 0;
        if (target instanceof EnderDragon dragon) {
            dragon.hurt(dragon.head, damageSource, this.damage);
        } else {
            DamageSources.applyDamage(target, this.damage, damageSource);
        }
        target.invulnerableTime = 0;

        // Strong dramatic isekai knockback (launches target forward & skyward!)
        Vec3 knock = new Vec3(dir.x * 3.6D, Math.max(1.35D, dir.y * 2.0D + 1.35D), dir.z * 3.6D);
        target.setDeltaMovement(target.getDeltaMovement().scale(0.25D).add(knock));
        target.hurtMarked = true;

        // Trigger blinding "Reincarnation Flash" (転生フラッシュ)
        this.entityData.set(DATA_FLASH_TICKS, 12);

        level().playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.TRUCK_IMPACT.get(), SoundSource.PLAYERS, 3.2F, 0.95F + random.nextFloat() * 0.12F);

        if (level() instanceof ServerLevel serverLevel) {
            double tx = target.getX();
            double ty = target.getY() + target.getBbHeight() * 0.5D;
            double tz = target.getZ();
            serverLevel.sendParticles(ParticleTypes.FLASH, tx, ty, tz, 2, 0.4D, 0.4D, 0.4D, 0.0D);
            serverLevel.sendParticles(ParticleTypes.END_ROD, tx, ty, tz, 36, 1.2D, 1.2D, 1.2D, 0.35D);
            serverLevel.sendParticles(ParticleTypes.FIREWORK, tx, ty, tz, 20, 0.9D, 0.9D, 0.9D, 0.28D);
            serverLevel.sendParticles(ParticleTypes.CLOUD, tx, ty, tz, 16, 1.0D, 0.8D, 1.0D, 0.12D);
        }
    }

    private void spawnClientEffects(Vec3 dir) {
        Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
        if (horiz.lengthSqr() > 1.0E-4D) {
            horiz = horiz.normalize();
        } else {
            horiz = new Vec3(0.0D, 0.0D, 1.0D);
        }
        Vec3 right = new Vec3(-horiz.z, 0.0D, horiz.x);

        // Tire dust / road smoke behind rear wheels
        for (int s = -1; s <= 1; s += 2) {
            Vec3 wheelPos = this.position()
                    .subtract(horiz.scale(TRUCK_LENGTH * 0.38D))
                    .add(right.scale(s * 1.25D))
                    .add(0.0D, 0.25D, 0.0D);
            level().addParticle(ParticleTypes.CLOUD, true,
                    wheelPos.x, wheelPos.y, wheelPos.z,
                    -dir.x * 0.15D + (random.nextDouble() - 0.5D) * 0.08D,
                    0.06D + random.nextDouble() * 0.05D,
                    -dir.z * 0.15D + (random.nextDouble() - 0.5D) * 0.08D);
        }

        // Diesel exhaust puff from rear-left undercarriage
        if (tickCount % 2 == 0) {
            Vec3 exhaust = this.position()
                    .subtract(horiz.scale(TRUCK_LENGTH * 0.48D))
                    .add(right.scale(-1.1D))
                    .add(0.0D, 0.55D, 0.0D);
            level().addParticle(ParticleTypes.LARGE_SMOKE, true,
                    exhaust.x, exhaust.y, exhaust.z,
                    -dir.x * 0.1D, 0.08D, -dir.z * 0.1D);
        }

        // Golden magic-circle sparkles while emerging
        if (getAge() < PORTAL_DURATION_TICKS) {
            Vec3 portal = getPortalOrigin();
            for (int i = 0; i < 4; i++) {
                double ang = random.nextDouble() * Math.PI * 2.0D;
                double r = 3.2D + random.nextDouble() * 1.2D;
                double px = portal.x + right.x * Math.cos(ang) * r;
                double py = portal.y + 1.8D + Math.sin(ang) * r;
                double pz = portal.z + right.z * Math.cos(ang) * r;
                level().addParticle(ParticleTypes.END_ROD, true, px, py, pz,
                        dir.x * 0.18D, 0.02D, dir.z * 0.18D);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putFloat("Damage", this.damage);
        compound.putFloat("DirX", this.entityData.get(DATA_DIR_X));
        compound.putFloat("DirY", this.entityData.get(DATA_DIR_Y));
        compound.putFloat("DirZ", this.entityData.get(DATA_DIR_Z));
        compound.putFloat("SpawnX", this.entityData.get(DATA_SPAWN_X));
        compound.putFloat("SpawnY", this.entityData.get(DATA_SPAWN_Y));
        compound.putFloat("SpawnZ", this.entityData.get(DATA_SPAWN_Z));
        compound.putInt("Age", getAge());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("Damage")) {
            this.damage = compound.getFloat("Damage");
        }
        if (compound.contains("DirX")) {
            this.entityData.set(DATA_DIR_X, compound.getFloat("DirX"));
            this.entityData.set(DATA_DIR_Y, compound.getFloat("DirY"));
            this.entityData.set(DATA_DIR_Z, compound.getFloat("DirZ"));
        }
        if (compound.contains("SpawnX")) {
            this.entityData.set(DATA_SPAWN_X, compound.getFloat("SpawnX"));
            this.entityData.set(DATA_SPAWN_Y, compound.getFloat("SpawnY"));
            this.entityData.set(DATA_SPAWN_Z, compound.getFloat("SpawnZ"));
        }
        this.entityData.set(DATA_AGE, compound.getInt("Age"));
    }
}
