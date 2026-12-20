package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.particle.ModParticles;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.api.entity.NoKnockbackProjectile;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.shield.ShieldEntity;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Enhanced Electrocute cone projectile:
 * - 100-block range cone hit detection
 * - 3x damage (set by EnhancedElectrocuteSpell)
 * - Bypasses invulnerability frames (invulnerableTime = 0)
 * - Briefly slows shocked targets
 * - Generates 100-block multi-bolt branching 3D lightning geometry for client rendering
 */
public class EnhancedElectrocuteProjectile extends Projectile implements NoKnockbackProjectile {
    public static final double MAX_RANGE = 100.0D;
    private static final int FAILSAFE_EXPIRE_TIME = 20 * 20;
    private static final double BASE_RADIUS = 1.2D;
    private static final double RADIUS_PER_BLOCK = 0.06D;

    private int age;
    private float damage;
    private boolean dealDamageActive = true;
    private List<Vec3> beamVectors;

    public EnhancedElectrocuteProjectile(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public EnhancedElectrocuteProjectile(Level level, LivingEntity owner) {
        this(ModEntities.ENHANCED_ELECTROCUTE_PROJECTILE.get(), level);
        setOwner(owner);
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public void setDealDamageActive() {
        this.dealDamageActive = true;
    }

    public int getAge() {
        return this.age;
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

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    private Vec3 getConeOrigin(Entity owner) {
        return owner.getEyePosition(1.0F).subtract(0.0D, 0.3D, 0.0D);
    }

    public double getVisualLength() {
        Entity owner = getOwner();
        if (owner == null) {
            return MAX_RANGE;
        }
        Vec3 origin = getConeOrigin(owner);
        Vec3 look = owner.getLookAngle().normalize();
        Vec3 end = origin.add(look.scale(MAX_RANGE));
        BlockHitResult clip = level().clip(new ClipContext(
                origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        return clip.getType() == HitResult.Type.BLOCK
                ? Math.max(2.0D, origin.distanceTo(clip.getLocation()))
                : MAX_RANGE;
    }

    /**
     * Generates 3 long-range jagged lightning bolts with crackling branches
     * in local +Z space (rotated to owner's look direction by EnhancedElectrocuteRenderer).
     */
    public void generateLightningBeams() {
        Random rand = new Random();
        beamVectors = new ArrayList<>();
        double length = getVisualLength();

        int mainBolts = 3;
        double stepSize = 2.5D;
        int steps = Math.max(4, (int) Math.ceil(length / stepSize));

        for (int b = 0; b < mainBolts; b++) {
            Vec3 current = new Vec3(0.0D, 0.0D, 0.0D);

            for (int s = 1; s <= steps; s++) {
                double z = Math.min(length, s * stepSize);
                double spread = 0.45D + (z / MAX_RANGE) * 2.2D;
                double nx = current.x * 0.65D + (rand.nextDouble() * 2.0D - 1.0D) * spread;
                double ny = current.y * 0.65D + (rand.nextDouble() * 2.0D - 1.0D) * spread;
                Vec3 next = new Vec3(nx, ny, z);

                beamVectors.add(current);
                beamVectors.add(next);

                if (rand.nextFloat() < 0.35F) {
                    int branchSteps = 2 + rand.nextInt(3);
                    Vec3 bStart = next;
                    double dirX = (rand.nextBoolean() ? 1.0D : -1.0D) * (0.6D + rand.nextDouble() * 1.2D);
                    double dirY = (rand.nextDouble() * 2.0D - 1.0D) * 0.9D;
                    for (int k = 0; k < branchSteps; k++) {
                        Vec3 bEnd = bStart.add(
                                dirX + (rand.nextDouble() - 0.5D) * 0.8D,
                                dirY + (rand.nextDouble() - 0.5D) * 0.8D,
                                1.2D + rand.nextDouble() * 1.4D
                        );
                        beamVectors.add(bStart);
                        beamVectors.add(bEnd);
                        bStart = bEnd;
                    }
                }

                current = next;
            }
        }
    }

    public List<Vec3> getBeamCache() {
        if (beamVectors == null) {
            generateLightningBeams();
        }
        return beamVectors;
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
        double visualRange = getVisualLength();

        Vec3 upRef = Math.abs(look.y) < 0.99D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        int sparkCount = Math.max(8, (int) Math.min(24, visualRange * 0.3D));
        for (int i = 0; i < sparkCount; i++) {
            double dist = 2.0D + random.nextDouble() * Math.max(0.5D, visualRange - 2.0D);
            double r = (0.4D + dist * 0.04D) * Math.sqrt(random.nextDouble());
            double theta = random.nextDouble() * Math.PI * 2.0D;
            Vec3 pos = origin.add(look.scale(dist))
                    .add(right.scale(Math.cos(theta) * r))
                    .add(up.scale(Math.sin(theta) * r));
            Vec3 vel = look.scale(0.5D + random.nextDouble() * 0.6D).add(
                    (random.nextDouble() - 0.5D) * 0.25D,
                    (random.nextDouble() - 0.5D) * 0.25D,
                    (random.nextDouble() - 0.5D) * 0.25D
            );
            level().addParticle(ModParticles.RAILGUN_SPARK.get(), true,
                    pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        Entity entity = entityHitResult.getEntity();
        Entity owner = getOwner();
        var damageSource = ModSpells.ENHANCED_ELECTROCUTE.get().getDamageSource(this, owner);

        entity.invulnerableTime = 0;
        if (DamageSources.applyDamage(entity, this.damage, damageSource)) {
            entity.invulnerableTime = 0;
            if (entity instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false, true));
            }
            spawnHitSparks(entity);
        }
    }

    private void spawnHitSparks(Entity target) {
        MagicManager.spawnParticles(
                level(),
                ParticleHelper.ELECTRICITY,
                target.getX(),
                target.getY() + target.getBbHeight() * 0.5D,
                target.getZ(),
                12,
                target.getBbWidth() / 3.0D,
                target.getBbHeight() / 3.0D,
                target.getBbWidth() / 3.0D,
                0.15D,
                true
        );
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ModParticles.RAILGUN_SPARK.get(),
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5D,
                    target.getZ(),
                    6,
                    target.getBbWidth() * 0.4D,
                    target.getBbHeight() * 0.4D,
                    target.getBbWidth() * 0.4D,
                    0.12D
            );
        }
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
