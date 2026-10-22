package com.mozzarella.entity;

import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.WormControlPayload;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 【蛆】——移植自 Koishi 的 <i>细雨无声定格</i>（DrizzleSilentFreeze）里的「彩虹蛆 / Bug蛆」。
 *
 * <p>原版是 MC 26.2 的实体，这边全套翻回 1.21.1：{@code ValueInput/Output} 存档换回
 * {@code CompoundTag}、{@code hurtServer} 换回 {@code hurt}、{@code EntitySpawnReason} 换回
 * {@code MobSpawnType}、渲染那套 render-state 也一并改回直接传实体（见 {@code WormRenderer}）。</p>
 *
 * <p><b>没有任何 AI</b>：原作那些见人就跑 / 冲脸 / 吐口水 / 被 Boss 吞噬的分支一条都没搬，
 * {@code registerGoals} 是空的。它只在被人操控时存在——松手、操控者掉线、对局结束，
 * 一律当场消失（见 {@code WormControlManager}）。所以也不会出现"AI 和玩家抢方向盘"那种手感。</p>
 *
 * <p><b>操控方式</b>：一直向前爬，玩家只管方向（A/D 转向），空格跳一下过台阶，Shift 松手。</p>
 */
public class WormEntity extends PathfinderMob {

    /** 头颅主人（= 死掉的那名玩家）。渲染端据此画玩家头，也用来认领操控权。 */
    private static final EntityDataAccessor<Optional<UUID>> DATA_HEAD_OWNER =
            SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    /** 是否正被人操控。 */
    private static final EntityDataAccessor<Boolean> DATA_CONTROLLED =
            SynchedEntityData.defineId(WormEntity.class, EntityDataSerializers.BOOLEAN);

    /** 原作的基础速度。实际速度 = 它 × {@code wormSpeedPercent}%。 */
    public static final double BASE_SPEED = 0.3D;

    /** 每 tick 转向角速度（度）。 */
    private static final float TURN_SPEED = 6.0f;
    /** 输入包超时：这么多 tick 没收到新输入就当松开了所有键（方向停转，但仍然向前爬）。 */
    private static final int INPUT_TIMEOUT_TICKS = 5;

    private String headOwnerName;
    /** 最近一次收到的输入位（{@link WormControlPayload} 的 BIT_*），服务端专用。 */
    private int inputBits;
    private int inputFreshTicks;
    /** 本 tick 的前后油门，由 {@link #travel(Vec3)} 顶替 {@code zza} 用。 */
    private float controlForward;

    public WormEntity(EntityType<? extends WormEntity> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                // 1.13.2.1：血量上限由 10 降到 1——区"一拳就死"（任何左键命中即当场毙命，
                // 配合 WormControlManager 里注册的 IsPlayerPunchable：不用刀、空手/任意物品都能打）。
                .add(Attributes.MAX_HEALTH, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, BASE_SPEED)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    /** <b>空的</b>：这只蛆没有任何自主行为，见类注释。 */
    @Override
    protected void registerGoals() {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HEAD_OWNER, Optional.empty());
        builder.define(DATA_CONTROLLED, false);
    }

    // ==================== 头颅 ====================

    /**
     * 把某个玩家的脑袋戴上去。
     *
     * <p>用的是真·玩家头颅物品放在头部装备栏里，交给原版 {@code CustomHeadLayer} 画——
     * 皮肤解析、离线玩家回退全是原版的事，我们不用碰。掉落率设 0，打死不掉头。</p>
     */
    public void setHeadOwner(UUID uuid, String name) {
        this.entityData.set(DATA_HEAD_OWNER, Optional.ofNullable(uuid));
        this.headOwnerName = name;
        if (uuid == null) {
            this.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            return;
        }
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile(uuid, name == null ? "" : name)));
        this.setItemSlot(EquipmentSlot.HEAD, head);
        this.setDropChance(EquipmentSlot.HEAD, 0.0F);
    }

    public UUID getHeadOwner() {
        return this.entityData.get(DATA_HEAD_OWNER).orElse(null);
    }

    // ==================== 操控 ====================

    public boolean isControlled() {
        return this.entityData.get(DATA_CONTROLLED);
    }

    public void setControlled(boolean controlled) {
        this.entityData.set(DATA_CONTROLLED, controlled);
        this.inputBits = 0;
        this.inputFreshTicks = 0;
    }

    /** 由 {@code WormControlManager} 校验身份后转交。 */
    public void acceptInput(int bits) {
        this.inputBits = bits;
        this.inputFreshTicks = INPUT_TIMEOUT_TICKS;
    }

    /**
     * 操控期间的朝向。
     *
     * <p><b>为什么是 {@code customServerAiStep} 而不是 {@code serverAiStep}</b>：后者在 1.21.1 里是
     * {@code final}，改不了；{@code customServerAiStep} 是它留给子类的唯一口子。</p>
     *
     * <p>油门<b>不在这里给</b>：这个口子跑在 {@code moveControl.tick()} 之前，而 {@code MoveControl}
     * 空闲时每 tick 都会 {@code setZza(0)}，在这里设的油门当场就被抹掉。前进量改由
     * {@link #travel(Vec3)} 直接顶替输入向量——那一步在 moveControl 之后，谁都盖不掉。</p>
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // 速度做成即时可配：每秒对一次表，改了配置不用重开局
        if (this.tickCount % 20 == 0) {
            AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
            double wanted = BASE_SPEED * Math.max(1, MozzarellaConfig.get().wormSpeedPercent) / 100.0;
            if (speed != null && Math.abs(speed.getBaseValue() - wanted) > 1.0E-4) {
                speed.setBaseValue(wanted);
            }
        }
        if (!this.isControlled()) {
            return;
        }
        if (this.inputFreshTicks > 0) {
            this.inputFreshTicks--;
        } else {
            this.inputBits = 0;
        }

        float yaw = this.getYRot();
        if ((this.inputBits & WormControlPayload.BIT_LEFT) != 0) {
            yaw -= TURN_SPEED;
        }
        if ((this.inputBits & WormControlPayload.BIT_RIGHT) != 0) {
            yaw += TURN_SPEED;
        }
        yaw = Mth.wrapDegrees(yaw);
        this.setYRot(yaw);
        this.yHeadRot = yaw;
        this.yBodyRot = yaw;
        this.setYHeadRot(yaw);

        float forward = 0.0f;
        if ((this.inputBits & WormControlPayload.BIT_FORWARD) != 0) {
            forward += 1.0f;
        }
        if ((this.inputBits & WormControlPayload.BIT_BACK) != 0) {
            forward -= 0.5f;
        }
        this.controlForward = forward;

        // 台阶到处都是，光靠自动上阶不够用，留一个跳
        if ((this.inputBits & WormControlPayload.BIT_JUMP) != 0 && this.onGround()) {
            this.jumpFromGround();
        }
    }

    /**
     * 被操控时的移动：W 前进、S 半速后退，方向由 {@link #customServerAiStep()} 定。
     *
     * <p><b>那句 {@code setSpeed} 不能省</b>——1.9.3.1 就栽在这上面：{@code LivingEntity#travel}
     * 真正用的乘数是 {@code getSpeed()}（{@code speed} 字段），而这个字段<b>只由
     * {@code MoveControl.tick()} 在 MOVE_TO 状态时写入</b>。我们把 AI 整个去掉之后
     * MoveControl 永远停在 WAIT，{@code speed} 就一直是初始值 0，
     * {@code moveRelative(0, ...)} 等于原地不动——方向能转（那只是 yRot），就是不走。
     * {@code MOVEMENT_SPEED} 属性也白设：它只是取值来源，没人去取。</p>
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (this.isControlled()) {
            this.setSpeed((float) this.getAttributeValue(Attributes.MOVEMENT_SPEED));
            travelVector = new Vec3(0.0D, travelVector.y, this.controlForward);
        }
        super.travel(travelVector);
    }

    // ==================== 杂项 ====================

    /** 一直留在场上，别被"离玩家太远"的常规清理带走——它是某个人的遗物。 */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID owner = this.getHeadOwner();
        if (owner != null) {
            tag.putUUID("WormHeadOwner", owner);
        }
        if (this.headOwnerName != null) {
            tag.putString("WormHeadName", this.headOwnerName);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("WormHeadOwner")) {
            this.setHeadOwner(tag.getUUID("WormHeadOwner"), tag.getString("WormHeadName"));
        }
        // 存档读回来时没有人在控它——而没人控的蛆本来就不该存在，交给管理器下一 tick 收走
        this.setControlled(false);
    }
}
