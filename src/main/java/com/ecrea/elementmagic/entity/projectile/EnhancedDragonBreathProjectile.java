package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.api.entity.NoKnockbackProjectile;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.shield.ShieldEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Enhanced Dragon Breath cone projectile:
 * - 100-block range cone hit detection
 * - 3x damage (set by EnhancedDragonBreathSpell)
 * - Bypasses invulnerability frames
 * - 100% guaranteed 32-block radius EnhancedDragonBreathPool creation on entity hit and terrain impact
 * - Long-range force-rendered dragon breath particle stream
 */
public class EnhancedDragonBreathProjectile extends Projectile implements NoKnockbackProjectile {
    public static final double MAX_RANGE = 100.0D;
    private static final int FAILSAFE_EXPIRE_TIME = 20 * 20;
    private static final double BASE_RADIUS = 1.2D;
    private static final double RADIUS_PER_BLOCK = 0.06D; // 1.2m at 0m -> 7.2m at 100m

    private int age;
    private float damage;
    private boolean dealDamageActive = true;

    public EnhancedDragonBreathProjectile(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public EnhancedDragonBreathProjectile(Level level, LivingEntity owner) {
        this(ModEntities.ENHANCED_DRAGON_BREATH_PROJECTILE.get(), level);
        setOwner(owner);
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public void setDealDamageActive() {
        this.dealDamageActive = true;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    private Vec3 getConeOrigin(Entity owner) {
        return owner.getEyePosition(1.0F).subtract(0.0D, 0.3D, 0.0D);
    }

    @Override
    public void tick() {
        super.tick();

        if (++age > FAILSAFE_EXPIRE_TIME) {
            discard();
            return;
        }

        Entity owner = getOwner();
        if (owner != null) {
            Vec3 ownerPos = owner.getEyePosition(1.0F).subtract(0.0D, 0.8D, 0.0D);
            this.setPos(ownerPos);
            this.setXRot(owner.getXRot());
            this.setYRot(owner.getYRot());
            this.yRotO = getYRot();
            this.xRotO = getXRot();
        }

        if (!level().isClientSide) {
            if (dealDamageActive) {
                for (Entity entity : getConeCollisions()) {
                    onHitEntity(new EntityHitResult(entity));
                }

                // Also guarantee an EnhancedDragonBreathPool where the breath strikes terrain within 100 blocks
                if (owner != null) {
                    Vec3 origin = getConeOrigin(owner);
                    Vec3 look = owner.getLookAngle().normalize();
                    Vec3 end = origin.add(look.scale(MAX_RANGE));
                    BlockHitResult blockHit = level().clip(new ClipContext(
                            origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
                    if (blockHit.getType() == HitResult.Type.BLOCK) {
                        createDragonBreathPuddle(blockHit.getLocation());
                    }
                }

                dealDamageActive = false;
            }
        } else {
            spawnParticles();
        }
    }

    private Set<Entity> getConeCollisions() {
        Set<Entity> hits = new HashSet<>();
        Entity owner = getOwner();
        if (owner == null) {
            return hits;
        }

        Vec3 origin = getConeOrigin(owner);
        Vec3 look = owner.getLookAngle().normalize();
        Vec3 end = origin.add(look.scale(MAX_RANGE));

        double maxRadius = BASE_RADIUS + MAX_RANGE * RADIUS_PER_BLOCK;
        AABB searchBox = new AABB(origin, end).inflate(maxRadius + 1.0D);

        List<LivingEntity> candidates = level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                target -> target != owner && target.isAlive()
        );

        for (LivingEntity target : candidates) {
            Vec3 targetCenter = target.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(origin);
            double projection = toTarget.dot(look);

            if (projection < 0.0D || projection > MAX_RANGE) {
                continue;
            }

            Vec3 closestPoint = origin.add(look.scale(projection));
            double perpDistSq = targetCenter.distanceToSqr(closestPoint);
            double allowedRadius = BASE_RADIUS + projection * RADIUS_PER_BLOCK + (target.getBbWidth() * 0.5D);

            if (perpDistSq <= allowedRadius * allowedRadius && hasLineOfSight(owner, target)) {
                hits.add(target);
            }
        }

        return hits;
    }

    private boolean hasLineOfSight(Entity start, Entity target) {
        Vec3 from = start.getEyePosition(1.0F);
        Vec3 to = new Vec3(target.getX(), target.getEyeY(), target.getZ());

        boolean shieldBlocked = Utils.raycastForEntity(
                start.level(), start, from, to, false, 0,
                entity -> entity instanceof ShieldEntity
        ).getType() == HitResult.Type.ENTITY;

        if (shieldBlocked) {
            return false;
        }

        return start.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, start
        )).getType() == HitResult.Type.MISS;
    }

    public void spawnParticles() {
        Entity owner = getOwner();
        if (!level().isClientSide || owner == null) {
            return;
        }

        Vec3 look = owner.getLookAngle().normalize();
        Vec3 origin = getConeOrigin(owner);

        // Stop visual stream at solid blocks, otherwise extend the full 100 blocks
        Vec3 maxEnd = origin.add(look.scale(MAX_RANGE));
        BlockHitResult clip = level().clip(new ClipContext(
                origin, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        double visualRange = clip.getType() == HitResult.Type.BLOCK
                ? origin.distanceTo(clip.getLocation())
                : MAX_RANGE;

        Vec3 upRef = Math.abs(look.y) < 0.99D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        // 1. High-velocity muzzle jet particles
        Vec3 muzzle = origin.add(look.scale(1.5D));
        for (int i = 0; i < 12; i++) {
            double ox = (random.nextDouble() - 0.5D) * 0.35D;
            double oy = (random.nextDouble() - 0.5D) * 0.35D;
            double oz = (random.nextDouble() - 0.5D) * 0.35D;
            double speed = 1.6D + random.nextDouble() * 0.9D;
            Vec3 vel = look.add(
                    (random.nextDouble() - 0.5D) * 0.16D,
                    (random.nextDouble() - 0.5D) * 0.16D,
                    (random.nextDouble() - 0.5D) * 0.16D
            ).normalize().scale(speed);
            level().addParticle(ParticleTypes.DRAGON_BREATH, true,
                    muzzle.x + ox, muzzle.y + oy, muzzle.z + oz,
                    vel.x, vel.y, vel.z);
        }

        // 2. Streamed dragon breath cone particles reaching all the way to visualRange (up to 100 blocks)
        int streamCount = Math.max(16, (int) Math.min(48, visualRange * 0.55D));
        for (int i = 0; i < streamCount; i++) {
            double dist = 1.5D + random.nextDouble() * Math.max(0.5D, visualRange - 1.5D);
            double coneRadius = (BASE_RADIUS + dist * RADIUS_PER_BLOCK) * 0.72D;
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double r = Math.sqrt(random.nextDouble()) * coneRadius;

            Vec3 radial = right.scale(Math.cos(angle) * r).add(up.scale(Math.sin(angle) * r));
            Vec3 spawnPos = origin.add(look.scale(dist)).add(radial);

            double forwardSpeed = 0.65D + random.nextDouble() * 0.65D;
            Vec3 vel = look.scale(forwardSpeed).add(radial.normalize().scale(0.06D));

            level().addParticle(ParticleTypes.DRAGON_BREATH, true,
                    spawnPos.x, spawnPos.y, spawnPos.z,
                    vel.x, vel.y, vel.z);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        Entity entity = entityHitResult.getEntity();
        entity.invulnerableTime = 0;
        if (DamageSources.applyDamage(entity, damage,
                ModSpells.ENHANCED_DRAGON_BREATH.get().getDamageSource(this, getOwner()))) {
            entity.invulnerableTime = 0;
            // Guaranteed 32-block radius EnhancedDragonBreathPool (100% chance)
            createDragonBreathPuddle(entity.position());
        }
    }

    private void createDragonBreathPuddle(Vec3 pos) {
        EnhancedDragonBreathPool pool = new EnhancedDragonBreathPool(level());
        pool.setOwner(getOwner());
        pool.setDamage(this.damage);
        pool.setRadius(EnhancedDragonBreathPool.DEFAULT_RADIUS);
        pool.moveTo(pos);
        this.level().addFreshEntity(pool);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putFloat("Damage", this.damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.damage = compound.getFloat("Damage");
    }
}
