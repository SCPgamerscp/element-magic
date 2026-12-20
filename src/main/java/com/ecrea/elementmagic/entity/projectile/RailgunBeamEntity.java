package com.ecrea.elementmagic.entity.projectile;

import com.ecrea.elementmagic.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * レールガン発射地点から鉄ブロックの現在位置／着弾点までを結ぶ
 * ビーム状の電磁プラズマ軌跡（尾）エンティティ。
 * 鉄ブロック消滅後も一定時間残留して細くなりながらフェードアウトする。
 */
public class RailgunBeamEntity extends Entity {

    public static final int FADE_DURATION_TICKS = 16;
    private static final int MAX_TOTAL_TICKS = 70;

    private static final EntityDataAccessor<Float> DATA_END_X =
            SynchedEntityData.defineId(RailgunBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_END_Y =
            SynchedEntityData.defineId(RailgunBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_END_Z =
            SynchedEntityData.defineId(RailgunBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_DETACHED =
            SynchedEntityData.defineId(RailgunBeamEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FADE_TICK =
            SynchedEntityData.defineId(RailgunBeamEntity.class, EntityDataSerializers.INT);

    public RailgunBeamEntity(EntityType<? extends RailgunBeamEntity> entityType, Level level) {
        super(entityType, level);
        this.noCulling = true;
    }

    public RailgunBeamEntity(Level level, Vec3 startPos, Vec3 initialEndPos) {
        this(ModEntities.RAILGUN_BEAM.get(), level);
        this.setPos(startPos.x, startPos.y, startPos.z);
        this.setEndPos(initialEndPos);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_END_X, 0.0f);
        this.entityData.define(DATA_END_Y, 0.0f);
        this.entityData.define(DATA_END_Z, 0.0f);
        this.entityData.define(DATA_DETACHED, false);
        this.entityData.define(DATA_FADE_TICK, 0);
    }

    public void setEndPos(Vec3 endPos) {
        this.entityData.set(DATA_END_X, (float) endPos.x);
        this.entityData.set(DATA_END_Y, (float) endPos.y);
        this.entityData.set(DATA_END_Z, (float) endPos.z);
    }

    public Vec3 getEndPos() {
        return new Vec3(
                this.entityData.get(DATA_END_X),
                this.entityData.get(DATA_END_Y),
                this.entityData.get(DATA_END_Z)
        );
    }

    public void detachAt(Vec3 finalEndPos) {
        this.setEndPos(finalEndPos);
        this.entityData.set(DATA_DETACHED, true);
    }

    public boolean isDetached() {
        return this.entityData.get(DATA_DETACHED);
    }

    public int getFadeTick() {
        return this.entityData.get(DATA_FADE_TICK);
    }

    public float getFadeProgress(float partialTick) {
        if (!this.isDetached()) return 0.0f;
        return Math.min(1.0f, (this.getFadeTick() + partialTick) / (float) FADE_DURATION_TICKS);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            if (this.isDetached()) {
                int fade = this.getFadeTick() + 1;
                this.entityData.set(DATA_FADE_TICK, fade);
                if (fade >= FADE_DURATION_TICKS) {
                    this.discard();
                    return;
                }
            }
            if (this.tickCount >= MAX_TOTAL_TICKS) {
                this.discard();
            }
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Vec3 start = this.position();
        Vec3 end = this.getEndPos();
        return new AABB(
                Math.min(start.x, end.x) - 4.0,
                Math.min(start.y, end.y) - 4.0,
                Math.min(start.z, end.z) - 4.0,
                Math.max(start.x, end.x) + 4.0,
                Math.max(start.y, end.y) + 4.0,
                Math.max(start.z, end.z) + 4.0
        );
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0D * 512.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("EndX")) {
            this.entityData.set(DATA_END_X, tag.getFloat("EndX"));
            this.entityData.set(DATA_END_Y, tag.getFloat("EndY"));
            this.entityData.set(DATA_END_Z, tag.getFloat("EndZ"));
        }
        this.entityData.set(DATA_DETACHED, tag.getBoolean("Detached"));
        this.entityData.set(DATA_FADE_TICK, tag.getInt("FadeTick"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("EndX", this.entityData.get(DATA_END_X));
        tag.putFloat("EndY", this.entityData.get(DATA_END_Y));
        tag.putFloat("EndZ", this.entityData.get(DATA_END_Z));
        tag.putBoolean("Detached", this.entityData.get(DATA_DETACHED));
        tag.putInt("FadeTick", this.entityData.get(DATA_FADE_TICK));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
