package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import com.ecrea.elementmagic.particle.ModParticles;
import com.ecrea.elementmagic.spell.ModSpells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 鉄ブロックを超高速で射出するレールガン弾エンティティ。
 * - オリジナルパーティクル（電撃スパーク・電磁リング・プラズマノード）のみを使用
 * - 発射地点から現在位置までビーム状の尾（RailgunBeamEntity）を引き続ける
 * - 敵エンティティを貫通し、地形（ブロック）に命中すると地形破壊なしの衝撃波・爆発を起こして消滅する
 */
public class RailgunIronBlockProjectile extends Projectile {

    private static final int MAX_LIFETIME_TICKS = 40;

    private float directDamage = 30.0f;
    private float shockwaveDamage = 18.0f;
    private float shockwaveRadius = 4.0f;
    private UUID beamEntityUuid;
    private final Set<Integer> piercedEntityIds = new HashSet<>();

    public RailgunIronBlockProjectile(EntityType<? extends RailgunIronBlockProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public RailgunIronBlockProjectile(Level level, LivingEntity shooter, float directDamage, float shockwaveDamage, float shockwaveRadius) {
        this(ModEntities.RAILGUN_IRON_BLOCK.get(), level);
        this.setOwner(shooter);
        this.directDamage = directDamage;
        this.shockwaveDamage = shockwaveDamage;
        this.shockwaveRadius = shockwaveRadius;
        this.setNoGravity(true);
    }

    public void setBeamEntity(RailgunBeamEntity beam) {
        this.beamEntityUuid = beam != null ? beam.getUUID() : null;
    }

    @Override
    protected void defineSynchedData() {
    }

    public void launch(Vec3 direction, double speed) {
        Vec3 norm = direction.normalize();
        this.setDeltaMovement(norm.scale(speed));
        double horiz = Math.sqrt(norm.x * norm.x + norm.z * norm.z);
        this.setYRot((float) (Math.atan2(norm.x, norm.z) * (180.0 / Math.PI)));
        this.setXRot((float) (Math.atan2(norm.y, horiz) * (180.0 / Math.PI)));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    private RailgunBeamEntity findBeam(ServerLevel serverLevel) {
        if (this.beamEntityUuid == null) return null;
        Entity e = serverLevel.getEntity(this.beamEntityUuid);
        return e instanceof RailgunBeamEntity beam ? beam : null;
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 prevPos = this.position();
        Vec3 velocity = this.getDeltaMovement();
        Vec3 nextPos = prevPos.add(velocity);

        if (!this.level().isClientSide()) {
            ServerLevel serverLevel = (ServerLevel) this.level();

            // 1. 地形（ブロック）との衝突をレイキャスト判定
            BlockHitResult blockHit = this.level().clip(new ClipContext(
                    prevPos, nextPos,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    this
            ));
            Vec3 endPos = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : nextPos;

            // 2. 移動線分上の敵エンティティをすべて貫通ヒット判定
            pierceEntitiesAlongSegment(serverLevel, prevPos, endPos, velocity);

            // 3. ビームの尾を現在位置まで伸ばす＋オリジナルパーティクル軌跡
            RailgunBeamEntity beam = findBeam(serverLevel);
            if (beam != null) {
                beam.setEndPos(endPos);
            }
            spawnCustomBeamTrail(serverLevel, prevPos, endPos);

            // 4. 地形命中時に衝撃波・爆発（地形破壊なし）
            if (blockHit.getType() != HitResult.Type.MISS) {
                this.setPos(endPos.x, endPos.y, endPos.z);
                if (beam != null) {
                    beam.detachAt(endPos);
                }
                detonateShockwave(serverLevel, endPos);
                this.discard();
                return;
            }

            if (this.tickCount >= MAX_LIFETIME_TICKS) {
                if (beam != null) {
                    beam.detachAt(endPos);
                }
                this.discard();
                return;
            }
        }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
    }

    private void pierceEntitiesAlongSegment(ServerLevel serverLevel, Vec3 start, Vec3 end, Vec3 velocity) {
        Entity owner = this.getOwner();
        AABB searchBox = this.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.25D);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                e -> e.isAlive() && !e.isSpectator() && e != owner && !piercedEntityIds.contains(e.getId())
        );

        Vec3 knockDir = velocity.lengthSqr() > 1.0e-6 ? velocity.normalize() : Vec3.ZERO;
        for (LivingEntity target : candidates) {
            AABB targetBox = target.getBoundingBox().inflate(0.65D);
            Optional<Vec3> hitOpt = targetBox.clip(start, end);
            if (hitOpt.isPresent() || targetBox.contains(start) || targetBox.contains(end)) {
                piercedEntityIds.add(target.getId());
                DamageSources.applyDamage(
                        target,
                        this.directDamage,
                        ModSpells.RAILGUN.get().getDamageSource(this, owner)
                );
                target.push(knockDir.x * 1.1D, Math.max(0.25D, knockDir.y * 0.5D), knockDir.z * 1.1D);
                target.hurtMarked = true;

                Vec3 hitPos = hitOpt.orElse(target.getBoundingBox().getCenter());
                serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(), hitPos.x, hitPos.y, hitPos.z, 18, 0.35, 0.35, 0.35, 0.35);
                serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), hitPos.x, hitPos.y, hitPos.z, 0, 1.2D, 0.0D, 0.0D, 1.0D);
                serverLevel.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 1.5f);
            }
        }
    }

    private void spawnCustomBeamTrail(ServerLevel serverLevel, Vec3 start, Vec3 end) {
        double dist = start.distanceTo(end);
        int steps = Math.max(3, (int) Math.ceil(dist * 3.0));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t;
            double z = start.z + (end.z - start.z) * t;
            serverLevel.sendParticles(ModParticles.RAILGUN_BEAM_NODE.get(), x, y, z, 1, 0.04, 0.04, 0.04, 0.02);
            if (i % 2 == 0) {
                serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(), x, y, z, 1, 0.14, 0.14, 0.14, 0.10);
            }
        }
        // 一定間隔で音速突破の電磁リングを生成
        if (this.tickCount % 2 == 1) {
            serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), end.x, end.y, end.z, 0, 1.0D, 0.0D, 0.0D, 1.0D);
        }
    }

    private void detonateShockwave(ServerLevel serverLevel, Vec3 impactPos) {
        Entity owner = this.getOwner();

        // オリジナルパーティクルによる大規模電磁衝撃波・爆発（地形破壊なし）
        serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), impactPos.x, impactPos.y, impactPos.z, 0, shockwaveRadius * 0.65D, 0.0D, 0.0D, 1.0D);
        serverLevel.sendParticles(ModParticles.RAILGUN_RING.get(), impactPos.x, impactPos.y + 0.15, impactPos.z, 0, shockwaveRadius * 0.42D, 0.0D, 0.0D, 1.0D);
        serverLevel.sendParticles(ModParticles.RAILGUN_BEAM_NODE.get(), impactPos.x, impactPos.y, impactPos.z, 32,
                shockwaveRadius * 0.28, shockwaveRadius * 0.28, shockwaveRadius * 0.28, 0.18);
        serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(), impactPos.x, impactPos.y, impactPos.z, 72,
                shockwaveRadius * 0.35, shockwaveRadius * 0.35, shockwaveRadius * 0.35, 0.55);

        // 水平リング状に飛び散るオリジナル電撃スパーク
        int ringPoints = 24;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI * i) / ringPoints;
            double vx = Math.cos(angle) * 0.55;
            double vz = Math.sin(angle) * 0.55;
            serverLevel.sendParticles(ModParticles.RAILGUN_SPARK.get(),
                    impactPos.x + Math.cos(angle) * 0.5,
                    impactPos.y + 0.2,
                    impactPos.z + Math.sin(angle) * 0.5,
                    0, vx, 0.08, vz, 1.0);
        }

        serverLevel.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.2f, 0.85f);
        serverLevel.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.8f, 1.2f);
        serverLevel.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.5f, 0.6f);

        // 範囲内の敵に衝撃波ダメージとノックバック
        AABB blastArea = new AABB(impactPos, impactPos).inflate(shockwaveRadius);
        List<LivingEntity> victims = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                blastArea,
                e -> e.isAlive() && !e.isSpectator() && e != owner
        );
        double radiusSq = shockwaveRadius * shockwaveRadius;
        for (LivingEntity victim : victims) {
            double distSq = victim.position().distanceToSqr(impactPos);
            if (distSq > radiusSq) continue;
            double dist = Math.sqrt(distSq);
            float falloff = (float) Math.max(0.35D, 1.0D - (dist / (shockwaveRadius * 1.25D)));
            DamageSources.applyDamage(
                    victim,
                    this.shockwaveDamage * falloff,
                    ModSpells.RAILGUN.get().getDamageSource(this, owner)
            );
            Vec3 push = victim.position().subtract(impactPos);
            if (push.lengthSqr() > 1.0e-5) {
                push = push.normalize();
                victim.push(push.x * 1.4D * falloff, 0.45D * falloff, push.z * 1.4D * falloff);
                victim.hurtMarked = true;
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("DirectDamage", this.directDamage);
        tag.putFloat("ShockwaveDamage", this.shockwaveDamage);
        tag.putFloat("ShockwaveRadius", this.shockwaveRadius);
        if (this.beamEntityUuid != null) {
            tag.putUUID("BeamEntityUuid", this.beamEntityUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DirectDamage")) this.directDamage = tag.getFloat("DirectDamage");
        if (tag.contains("ShockwaveDamage")) this.shockwaveDamage = tag.getFloat("ShockwaveDamage");
        if (tag.contains("ShockwaveRadius")) this.shockwaveRadius = tag.getFloat("ShockwaveRadius");
        if (tag.hasUUID("BeamEntityUuid")) this.beamEntityUuid = tag.getUUID("BeamEntityUuid");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }
}
