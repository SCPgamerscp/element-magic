package com.ecrea.elementmagic.event;

import com.ecrea.elementmagic.ElementMagicMod;
import com.ecrea.elementmagic.effect.ModMobEffects;
import io.redspace.ironsspellbooks.entity.mobs.MagicSummon;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.*;

/**
 * Handles 投擲の王 (King of Throwing) projectile velocity multiplication (5 * spellLevel),
 * ally/summon aura support, direction-preserving network velocity capping (avoids vanilla's
 * +-3.9/axis ClientboundSetEntityMotionPacket distortion), swept anti-tunneling collision,
 * 1000-block max travel limit + unloaded-chunk freeze guard, and sonic-boom trail FX.
 */
@Mod.EventBusSubscriber(modid = ElementMagicMod.MOD_ID)
public final class KingOfThrowingHandler {

    private static final String TAG_BOOSTED = "em_kot_boosted";
    private static final String TAG_PENDING = "em_kot_pending";
    private static final String TAG_MULT = "em_kot_mult";
    private static final String TAG_VX = "em_kot_vx";
    private static final String TAG_VY = "em_kot_vy";
    private static final String TAG_VZ = "em_kot_vz";
    private static final String TAG_HAS_TRUE_VEL = "em_kot_has_tv";
    private static final String TAG_DIST_TRAVELED = "em_kot_dist";

    private static final double MAX_SYNC_SPEED = 3.8D;
    private static final double MAX_TRAVEL_DISTANCE = 1000.0D;
    private static final double ALLY_RADIUS = 32.0D;
    private static final int SOUND_COOLDOWN_TICKS = 4;

    private static final DustParticleOptions TRAIL_CYAN =
            new DustParticleOptions(new Vector3f(0.20F, 0.92F, 1.0F), 1.05F);
    private static final DustParticleOptions TRAIL_GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.25F), 1.05F);

    private static final Map<ResourceKey<Level>, Set<UUID>> TRACKED_PROJECTILES = new HashMap<>();
    private static final Map<UUID, Long> LAST_SOUND_TICK = new HashMap<>();

    private KingOfThrowingHandler() {
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        TRACKED_PROJECTILES.clear();
        LAST_SOUND_TICK.clear();
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(event.getEntity() instanceof Projectile projectile)) {
            return;
        }
        CompoundTag data = projectile.getPersistentData();
        if (data.getBoolean(TAG_BOOSTED)) {
            trackProjectile(serverLevel, projectile);
            return;
        }

        int buffLevel = findBuffLevelForProjectile(serverLevel, projectile);
        if (buffLevel <= 0) {
            return;
        }

        double multiplier = 5.0D * buffLevel;
        data.putDouble(TAG_MULT, multiplier);

        if (projectile.getDeltaMovement().lengthSqr() > 1.0E-6D) {
            applyVelocityBoost(serverLevel, projectile, multiplier);
        } else {
            data.putBoolean(TAG_PENDING, true);
        }
        trackProjectile(serverLevel, projectile);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START || event.level.isClientSide() || !(event.level instanceof ServerLevel serverLevel)) {
            return;
        }
        Set<UUID> tracked = TRACKED_PROJECTILES.get(serverLevel.dimension());
        if (tracked == null || tracked.isEmpty()) {
            return;
        }

        Iterator<UUID> it = tracked.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            Entity raw = serverLevel.getEntity(id);
            if (!(raw instanceof Projectile proj) || proj.isRemoved() || proj.tickCount > 400) {
                it.remove();
                continue;
            }

            CompoundTag data = proj.getPersistentData();
            if (data.getBoolean(TAG_PENDING) && !data.getBoolean(TAG_BOOSTED)) {
                if (proj.getDeltaMovement().lengthSqr() > 1.0E-6D) {
                    double mult = data.getDouble(TAG_MULT);
                    if (mult > 1.0D) {
                        applyVelocityBoost(serverLevel, proj, mult);
                    }
                    data.remove(TAG_PENDING);
                } else if (proj.tickCount > 10) {
                    data.remove(TAG_PENDING);
                    it.remove();
                }
                continue;
            }

            if (!data.getBoolean(TAG_BOOSTED)) {
                it.remove();
                continue;
            }

            Vec3 currentDelta = proj.getDeltaMovement();
            if (currentDelta.lengthSqr() < 0.0025D || proj.onGround()) {
                data.remove(TAG_HAS_TRUE_VEL);
                it.remove();
                continue;
            }

            Vec3 start = proj.position();
            boolean useTrueVel = data.getBoolean(TAG_HAS_TRUE_VEL);
            Vec3 trueVel = useTrueVel
                    ? new Vec3(data.getDouble(TAG_VX), data.getDouble(TAG_VY), data.getDouble(TAG_VZ))
                    : currentDelta;

            double trueSpeed = trueVel.length();
            if (trueSpeed < 0.08D) {
                data.remove(TAG_HAS_TRUE_VEL);
                it.remove();
                continue;
            }

            double distTraveled = data.getDouble(TAG_DIST_TRAVELED);
            double remainingBudget = MAX_TRAVEL_DISTANCE - distTraveled;
            if (remainingBudget <= 0.0D || !isChunkLoadedAt(serverLevel, start)) {
                finishProjectileAtLimit(serverLevel, proj, data);
                it.remove();
                continue;
            }

            Vec3 dir = trueVel.scale(1.0D / trueSpeed);
            double stepDist = Math.min(trueSpeed, remainingBudget);
            boolean reachedLimit = (stepDist >= remainingBudget - 1.0E-4D);

            // Clamp step strictly to currently loaded chunks so we NEVER trigger synchronous chunk generation freezes
            double safeLoadedDist = computeLoadedSegmentLength(serverLevel, start, dir, stepDist);
            boolean hitUnloadedBoundary = (safeLoadedDist < stepDist - 0.5D);
            double effectiveDist = Math.max(0.0D, safeLoadedDist);
            Vec3 end = start.add(dir.scale(effectiveDist));
            Vec3 visualEnd = end;

            if (effectiveDist > 1.5D) {
                BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                        start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, proj
                ));
                Vec3 searchEnd = (blockHit.getType() != HitResult.Type.MISS) ? blockHit.getLocation() : end;

                EntityHitCandidate entityHit = findClosestEntityOnSegment(serverLevel, proj, start, searchEnd);
                if (entityHit != null) {
                    visualEnd = entityHit.hitPos;
                    double syncSpeed = Math.min(trueSpeed, MAX_SYNC_SPEED);
                    Vec3 syncVel = dir.scale(syncSpeed);
                    double distToHit = start.distanceTo(entityHit.hitPos);
                    if (distToHit > 0.35D) {
                        Vec3 snap = entityHit.hitPos.subtract(dir.scale(0.22D));
                        proj.setPos(snap.x, snap.y, snap.z);
                    }
                    setSyncedVelocityAndRotation(proj, syncVel);
                    data.putDouble(TAG_DIST_TRAVELED, distTraveled + distToHit);
                    spawnImpactFlash(serverLevel, entityHit.hitPos);
                    spawnFlightTrail(serverLevel, start, visualEnd, dir, proj.tickCount);
                    applyGravityAndDragToTrueVel(proj, data, trueVel);
                    continue;
                } else if (blockHit.getType() != HitResult.Type.MISS) {
                    visualEnd = blockHit.getLocation();
                    double syncSpeed = Math.min(trueSpeed, MAX_SYNC_SPEED);
                    Vec3 syncVel = dir.scale(syncSpeed);
                    double distToBlock = start.distanceTo(blockHit.getLocation());
                    if (distToBlock > 0.35D) {
                        Vec3 snap = blockHit.getLocation().subtract(dir.scale(0.22D));
                        proj.setPos(snap.x, snap.y, snap.z);
                    }
                    setSyncedVelocityAndRotation(proj, syncVel);
                    data.putDouble(TAG_DIST_TRAVELED, distTraveled + distToBlock);
                    spawnImpactFlash(serverLevel, blockHit.getLocation());
                    spawnFlightTrail(serverLevel, start, visualEnd, dir, proj.tickCount);
                    data.remove(TAG_HAS_TRUE_VEL);
                    continue;
                }
            }

            if (reachedLimit || hitUnloadedBoundary) {
                spawnFlightTrail(serverLevel, start, visualEnd, dir, proj.tickCount);
                finishProjectileAtLimit(serverLevel, proj, data);
                it.remove();
                continue;
            }

            data.putDouble(TAG_DIST_TRAVELED, distTraveled + effectiveDist);
            if (useTrueVel && trueSpeed > MAX_SYNC_SPEED) {
                double extraDist = Math.max(0.0D, effectiveDist - MAX_SYNC_SPEED);
                Vec3 nextBase = start.add(dir.scale(extraDist));
                proj.setPos(nextBase.x, nextBase.y, nextBase.z);
                setSyncedVelocityAndRotation(proj, dir.scale(MAX_SYNC_SPEED));
                applyGravityAndDragToTrueVel(proj, data, trueVel);
            } else if (useTrueVel) {
                setSyncedVelocityAndRotation(proj, trueVel);
                data.remove(TAG_HAS_TRUE_VEL);
            }

            spawnFlightTrail(serverLevel, start, visualEnd, dir, proj.tickCount);
        }
    }

    private static double computeLoadedSegmentLength(ServerLevel level, Vec3 start, Vec3 dir, double maxDist) {
        double sampleStep = 8.0D;
        double safe = 0.0D;
        for (double d = sampleStep; d <= maxDist; d += sampleStep) {
            Vec3 p = start.add(dir.scale(d));
            if (!isChunkLoadedAt(level, p)) {
                return safe;
            }
            safe = d;
        }
        Vec3 finalPos = start.add(dir.scale(maxDist));
        return isChunkLoadedAt(level, finalPos) ? maxDist : safe;
    }

    private static boolean isChunkLoadedAt(ServerLevel level, Vec3 pos) {
        int chunkX = SectionPos.blockToSectionCoord(Mth.floor(pos.x));
        int chunkZ = SectionPos.blockToSectionCoord(Mth.floor(pos.z));
        return level.hasChunk(chunkX, chunkZ);
    }

    private static void finishProjectileAtLimit(ServerLevel level, Projectile proj, CompoundTag data) {
        data.remove(TAG_HAS_TRUE_VEL);
        Entity owner = proj.getOwner();
        if (proj instanceof ThrownTrident && owner instanceof ServerPlayer player && player.isAlive() && player.level() == level) {
            proj.setPos(player.getX(), player.getY() + 0.8D, player.getZ());
            proj.setDeltaMovement(Vec3.ZERO);
            proj.hasImpulse = true;
            proj.hurtMarked = true;
            return;
        }
        Vec3 pos = proj.position();
        if (isChunkLoadedAt(level, pos)) {
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 4, 0.1D, 0.1D, 0.1D, 0.02D);
        }
        proj.discard();
    }

    private static void applyVelocityBoost(ServerLevel level, Projectile projectile, double multiplier) {
        CompoundTag data = projectile.getPersistentData();
        data.putBoolean(TAG_BOOSTED, true);
        data.remove(TAG_PENDING);
        data.putDouble(TAG_DIST_TRAVELED, 0.0D);

        Vec3 oldVel = projectile.getDeltaMovement();
        Vec3 trueVel = oldVel.scale(multiplier);
        double trueSpeed = trueVel.length();
        Vec3 dir = trueSpeed > 1.0E-6D ? trueVel.scale(1.0D / trueSpeed) : new Vec3(0, 0, 1);

        if (trueSpeed > MAX_SYNC_SPEED) {
            Vec3 syncVel = dir.scale(MAX_SYNC_SPEED);
            setSyncedVelocityAndRotation(projectile, syncVel);

            if (projectile instanceof AbstractArrow arrow) {
                double damageScale = trueSpeed / MAX_SYNC_SPEED;
                arrow.setBaseDamage(arrow.getBaseDamage() * damageScale);
            }

            data.putBoolean(TAG_HAS_TRUE_VEL, true);
            data.putDouble(TAG_VX, trueVel.x);
            data.putDouble(TAG_VY, trueVel.y);
            data.putDouble(TAG_VZ, trueVel.z);
        } else {
            setSyncedVelocityAndRotation(projectile, trueVel);
            data.remove(TAG_HAS_TRUE_VEL);
        }

        Vec3 pos = projectile.position();
        spawnSonicRing(level, pos.add(dir.scale(0.4D)), dir, 0.75D, 14);

        Entity owner = projectile.getOwner();
        UUID soundKey = owner != null ? owner.getUUID() : projectile.getUUID();
        long now = level.getGameTime();
        Long last = LAST_SOUND_TICK.get(soundKey);
        if (last == null || now - last >= SOUND_COOLDOWN_TICKS) {
            LAST_SOUND_TICK.put(soundKey, now);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.32F, 1.95F);
            level.playSound(null, pos.x, pos.y, pos.z,
                    SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.55F, 1.65F);
        }
    }

    private static void applyGravityAndDragToTrueVel(Projectile proj, CompoundTag data, Vec3 trueVel) {
        double drag = 0.99D;
        double gravity = 0.0D;
        if (!proj.isNoGravity()) {
            if (proj instanceof AbstractArrow) {
                gravity = 0.05D;
            } else if (proj instanceof ThrowableProjectile) {
                gravity = 0.03D;
            } else {
                gravity = 0.04D;
            }
        }
        Vec3 nextTrueVel = new Vec3(
                trueVel.x * drag,
                trueVel.y * drag - gravity,
                trueVel.z * drag
        );
        data.putDouble(TAG_VX, nextTrueVel.x);
        data.putDouble(TAG_VY, nextTrueVel.y);
        data.putDouble(TAG_VZ, nextTrueVel.z);
    }

    private static void setSyncedVelocityAndRotation(Projectile proj, Vec3 syncVel) {
        proj.setDeltaMovement(syncVel);
        double horiz = syncVel.horizontalDistance();
        if (horiz > 1.0E-5D || Math.abs(syncVel.y) > 1.0E-5D) {
            float yaw = (float) (Mth.atan2(syncVel.x, syncVel.z) * (180.0D / Math.PI));
            float pitch = (float) (Mth.atan2(syncVel.y, horiz) * (180.0D / Math.PI));
            proj.setYRot(yaw);
            proj.setXRot(pitch);
            proj.yRotO = yaw;
            proj.xRotO = pitch;
        }
        proj.hasImpulse = true;
        proj.hurtMarked = true;
    }

    private static void trackProjectile(ServerLevel level, Projectile projectile) {
        TRACKED_PROJECTILES
                .computeIfAbsent(level.dimension(), k -> new HashSet<>())
                .add(projectile.getUUID());
    }

    private static int findBuffLevelForProjectile(ServerLevel level, Projectile projectile) {
        Entity owner = projectile.getOwner();
        int bestLevel = 0;

        if (owner instanceof LivingEntity livingOwner) {
            MobEffectInstance ownEff = livingOwner.getEffect(ModMobEffects.KING_OF_THROWING.get());
            if (ownEff != null) {
                bestLevel = Math.max(bestLevel, ownEff.getAmplifier() + 1);
            }
        }

        Vec3 anchor = owner != null ? owner.position() : projectile.position();
        AABB searchBox = new AABB(
                anchor.x - ALLY_RADIUS, anchor.y - ALLY_RADIUS, anchor.z - ALLY_RADIUS,
                anchor.x + ALLY_RADIUS, anchor.y + ALLY_RADIUS, anchor.z + ALLY_RADIUS
        );

        List<LivingEntity> buffedEntities = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                e -> e != null && e.isAlive() && e.hasEffect(ModMobEffects.KING_OF_THROWING.get())
        );

        for (LivingEntity buffed : buffedEntities) {
            MobEffectInstance eff = buffed.getEffect(ModMobEffects.KING_OF_THROWING.get());
            if (eff == null) {
                continue;
            }
            int effLevel = eff.getAmplifier() + 1;
            if (effLevel <= bestLevel) {
                continue;
            }
            if (isCasterAllyOrSummon(buffed, owner, projectile)) {
                bestLevel = effLevel;
            }
        }

        return bestLevel;
    }

    private static boolean isCasterAllyOrSummon(LivingEntity buffed, Entity owner, Projectile projectile) {
        if (owner == null) {
            return projectile.distanceToSqr(buffed) <= 16.0D;
        }
        if (owner == buffed) {
            return true;
        }
        if (owner instanceof OwnableEntity ownable && buffed.getUUID().equals(ownable.getOwnerUUID())) {
            return true;
        }
        if (owner instanceof TamableAnimal tamable && tamable.isOwnedBy(buffed)) {
            return true;
        }
        if (owner instanceof MagicSummon summon && summon.getSummoner() == buffed) {
            return true;
        }
        if (owner instanceof LivingEntity livingOwner) {
            if (buffed.isAlliedTo(livingOwner) || livingOwner.isAlliedTo(buffed)) {
                return true;
            }
            if (buffed instanceof Player && livingOwner instanceof Player) {
                MinecraftServer server = buffed.level().getServer();
                if (server != null && !server.isPvpAllowed()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static EntityHitCandidate findClosestEntityOnSegment(
            ServerLevel level, Projectile proj, Vec3 start, Vec3 end) {
        AABB sweepBox = proj.getBoundingBox().expandTowards(end.subtract(start)).inflate(0.8D);
        Entity owner = proj.getOwner();

        Entity closest = null;
        Vec3 closestHitPos = null;
        double closestDistSqr = Double.MAX_VALUE;

        List<Entity> candidates = level.getEntities(proj, sweepBox, e -> canSweepHit(proj, owner, e));
        for (Entity candidate : candidates) {
            AABB box = candidate.getBoundingBox().inflate(Math.max(0.35D, candidate.getPickRadius()));
            Optional<Vec3> hit = box.clip(start, end);
            if (hit.isPresent()) {
                double d2 = start.distanceToSqr(hit.get());
                if (d2 < closestDistSqr) {
                    closestDistSqr = d2;
                    closest = candidate;
                    closestHitPos = hit.get();
                }
            } else if (box.contains(start)) {
                closest = candidate;
                closestHitPos = start;
                break;
            }
        }

        return closest != null ? new EntityHitCandidate(closest, closestHitPos) : null;
    }

    private static boolean canSweepHit(Projectile proj, Entity owner, Entity target) {
        if (target == null || target == proj || target.isSpectator() || !target.isAlive()) {
            return false;
        }
        if (!target.isPickable() && !(target instanceof PartEntity<?>)) {
            return false;
        }
        if (owner != null) {
            if (target == owner || target.isPassengerOfSameVehicle(owner)) {
                return false;
            }
            if (target instanceof PartEntity<?> part && part.getParent() == owner) {
                return false;
            }
        }
        return true;
    }

    private static void spawnFlightTrail(ServerLevel level, Vec3 start, Vec3 end, Vec3 dir, int tickCount) {
        double dist = start.distanceTo(end);
        if (dist < 0.2D) {
            return;
        }
        int steps = Math.min(20, Math.max(2, (int) Math.ceil(dist * 0.65D)));
        for (int i = 0; i < steps; i++) {
            double t = (double) i / (double) steps;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t;
            double z = start.z + (end.z - start.z) * t;
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.01D, 0.01D, 0.01D, 0.0D);
            } else {
                level.sendParticles((i % 4 == 1) ? TRAIL_CYAN : TRAIL_GOLD, x, y, z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
            }
        }
        if (tickCount % 2 == 0) {
            Vec3 mid = start.lerp(end, 0.5D);
            spawnSonicRing(level, mid, dir, 0.55D, 10);
        }
    }

    private static void spawnSonicRing(ServerLevel level, Vec3 center, Vec3 dir, double radius, int points) {
        Vec3 up = Math.abs(dir.y) > 0.9D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();

        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0D * i) / points;
            Vec3 offset = right.scale(Math.cos(angle) * radius).add(realUp.scale(Math.sin(angle) * radius));
            Vec3 p = center.add(offset);
            level.sendParticles((i % 2 == 0) ? TRAIL_CYAN : TRAIL_GOLD, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnImpactFlash(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 6, 0.18D, 0.18D, 0.18D, 0.08D);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 4, 0.12D, 0.12D, 0.12D, 0.06D);
    }

    private record EntityHitCandidate(Entity entity, Vec3 hitPos) {
    }
}
