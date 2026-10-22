package com.mozzarella.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.CocoLivestream;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 【直播设备】——泽渡可可放下的摄像机。观众的视角会被切到它这里（见 {@link CocoLivestream}）。
 *
 * <p>寿命与可破坏性都做了：到时自动下播，也可以被人提前打掉断播——前者控节奏，后者给对手反制手段。
 * 同时只允许存在一台，新放的会顶掉旧的。</p>
 */
public class LivestreamEntity extends Entity {

    /** 是否出镜。同步给客户端，用于渲染时决定画面里有没有可可（也决定千里眼是否计入观众）。 */
    private static final EntityDataAccessor<Boolean> ON_CAMERA =
            SynchedEntityData.defineId(LivestreamEntity.class, EntityDataSerializers.BOOLEAN);

    /** 主播 UUID。 */
    private UUID owner;

    /** 正在观看的玩家。仅服务端有效。 */
    private final Set<UUID> viewers = new HashSet<>();

    /** 剩余寿命（tick）。 */
    private int lifeTicks;

    public LivestreamEntity(EntityType<? extends LivestreamEntity> type, Level level) {
        super(type, level);
        this.lifeTicks = MozzarellaConfig.get().cocoStreamSeconds * 20;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ON_CAMERA, false);
    }

    public UUID getOwner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    public boolean isOnCamera() {
        return this.entityData.get(ON_CAMERA);
    }

    public void setOnCamera(boolean onCamera) {
        this.entityData.set(ON_CAMERA, onCamera);
    }

    public Set<UUID> getViewers() {
        return viewers;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (--lifeTicks <= 0) {
            CocoLivestream.endStream(this, "message.mozzarella.coco.stream_ended");
        }
    }

    /** 可被打掉：任何伤害都直接断播。 */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        if (source.getEntity() instanceof Player) {
            CocoLivestream.endStream(this, "message.mozzarella.coco.stream_destroyed");
            return true;
        }
        return false;
    }

    /**
     * 右键设备：拿着自拍照右键 = 代播；否则 = 进/出直播间。
     *
     * <p>不另做"选择观看"的界面：想看就得走到设备跟前，这本身就是暴露自己的代价。</p>
     */
    @Override
    public net.minecraft.world.InteractionResult interact(Player player, net.minecraft.world.InteractionHand hand) {
        if (level().isClientSide || !(player instanceof net.minecraft.server.level.ServerPlayer sp)) {
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (player.getItemInHand(hand).is(com.mozzarella.item.ModItems.COCO_PHOTO)) {
            CocoLivestream.proxyBroadcast(sp, this);
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        CocoLivestream.toggleViewer(sp, this);
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            owner = tag.getUUID("Owner");
        }
        lifeTicks = tag.getInt("LifeTicks");
        setOnCamera(tag.getBoolean("OnCamera"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putInt("LifeTicks", lifeTicks);
        tag.putBoolean("OnCamera", isOnCamera());
    }

    /** 供 {@link CocoLivestream} 在对局结束等场合直接清场。 */
    public void discardQuietly() {
        if (level() instanceof ServerLevel) {
            discard();
        }
    }
}
