package com.mozzarella.entity;

import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.MeituanRole;

import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 【外卖摩托】——可骑乘实体，顶速 ≈ 7.2 格/秒，大于玩家疾跑（≈5.6 格/秒）（Bug 175）。
 *
 * <p><b>基类用 {@link Entity}</b> 而不是 Mob：宿主 {@code Mob#interact} 是 final 的，且交互链路
 * 中拦着一串"重要交互"（名牌/刷怪蛋/拴绳），实机骑不上去；项目内已验证的坐骑
 * {@link RcCarEntity} 就是 Entity 基类 + 直接覆写 {@link Entity#interact}——照抄该模式。</p>
 *
 * <p>操控照宿主轮椅：W/S 前进后退、A/D 原地转车头，Shift 下车；骑乘资格默认仅外卖员
 * （{@code meituanMotorcycleOthersCanRide} 放开）。打不坏：伤害转给乘客。
 * 对局结束由 {@code MeituanDelivery} 统一移除，不回收物品。</p>
 */
public class MotorcycleEntity extends Entity {

    /**
     * 满油门速度（格/tick）。Bug 175（用户定稿）：原 0.1575（3.15 格/秒）比玩家疾跑还慢；
     * <b>按疾跑推导取 0.36（≈ 7.2 格/秒）</b>——明确大于疾跑 ≈ 5.6 格/秒（0.28 格/tick）。
     *
     * <p>备注（轮椅 javap 读数，仅供对照，最终值按用户定的 0.36）：宿主 WheelchairEntity
     * MOVEMENT_SPEED 属性 = 1.0、骑乘 getRiddenSpeed = 属性 × 0.225 → speed 场 = 0.225；
     * 原版骑乘物理地面稳态系数 ≈ 2.16（用玩家步行 0.1 属性 ≈ 4.317 格/秒锚定），
     * 即轮椅 ≈ 0.485 格/tick ≈ 9.7 格/秒，其 80% ≈ 0.388——用户按疾跑口径另行定稿 0.36。</p>
     */
    private static final double BASE_SPEED = 0.36;
    /** 油门加速度（格/tick²）：原 0.04 在 0.36 顶速下要 9 tick 才到顶，提到 0.08（约 4~5 tick 到顶）。 */
    private static final double ACCELERATION = 0.08;
    /** 倒车相对前进的速度比例。 */
    private static final double REVERSE_FACTOR = 0.25;
    /** A/D 原地转向的每 tick 角速度（度），带一点惯性。 */
    private static final float TURN_SPEED = 2.2f;

    /**
     * Bug 176：引擎音的定点播放间隔（tick）。
     *
     * <p><b>1.13.2.5 实测</b>：素材 {@code meituan_motorcycle_move.ogg} 解析出来是
     * 44100 Hz 立体声、{@code 195584} 个采样 = <b>4.435 秒 = 88.7 tick</b>。旧的 89 tick
     * 其实已经"大致等长"，但两者只差 0.3 tick，任何一点调度抖动都会让上一次还没播完就叠上
     * 下一次（听感就是"重复播放的噪音"）。现在取 <b>90 tick（4.5 秒）</b>——比素材长 1.3 tick，
     * 保证尾音播完再起下一段，既不叠音也不会出现空档。</p>
     */
    private static final int ENGINE_SOUND_INTERVAL_TICKS = 90;
    /**
     * 1.13.2.0 起压低引擎音音量，1.13.2.5 再降到一半：原为 {@code 1.0f} → 现在 {@code 0.25f}
     * （即最初音量的 25%）。
     *
     * <p><b>这个参数是"音量"，不是"传播范围"</b>：它随 {@code level.playSound} 打进
     * {@code ClientboundSoundPacket} 的 volume 字段，客户端 {@code SoundInstance#getVolume()}
     * 读到的就是它，最终增益 = 该音量 × 距离衰减——所以调小它<b>听感确实变小</b>。
     * 副作用是同一参数也参与 {@code isAudible} 判定（可听半径 ≈ 音量 × 16 格），
     * 故 0.25 时传播距离约为 4 格。若将来需要"仅降低音量、保留 16 格传播"，
     * 得改成服务端按 1.0 广播 + 客户端对这条音效单独缩音量。</p>
     */
    private static final float ENGINE_SOUND_VOLUME = 0.25f;
    /** 低于这个纵向速度（格/tick）就不算"行驶中"，引擎音停（≈ 1 格/秒以下的溜车不算）。 */
    private static final double ENGINE_SOUND_MIN_SPEED = 0.05;

    /** 输入新鲜期（tick）：收不到新包这么久就把输入清掉，避免下车后残留油门。 */
    private static final int INPUT_TIMEOUT_TICKS = 5;

    private UUID ownerUUID;
    /** 当前纵向速度。 */
    private double speed;
    /** 转向残留角速度。 */
    private float deltaRotation;
    /** 最近一份输入还剩几 tick 有效（Bug 修复 135，照 RcCarEntity）。 */
    private int inputFreshTicks;
    /** Bug 176：距下一次引擎音还剩几 tick（服务端 tick 维护，客户端不播）。 */
    private int engineSoundCooldown;

    // ---- 客户端插值（非生物实体没有默认平滑，照 RcCarEntity 的 Boat 式步进）----
    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;

    public MotorcycleEntity(EntityType<? extends MotorcycleEntity> type, Level level) {
        super(type, level);
    }

    public void setOwner(Player player) {
        this.ownerUUID = player.getUUID();
    }

    public boolean isOwner(Player player) {
        return ownerUUID != null && ownerUUID.equals(player.getUUID());
    }

    // ==================== 基础属性 ====================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // 摩托没有需要同步的额外数据
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag compoundTag) {
        // 对局结束统一清理，无需持久化
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag compoundTag) {
        // 对局结束统一清理，无需持久化
    }

    @Override
    public boolean canBeCollidedWith() {
        // Bug 修复 12：摩托不挡人（无碰撞箱），但可交互骑乘
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    @Override
    public boolean isCustomNameVisible() {
        return false;
    }

    @Override
    public float maxUpStep() {
        return 1.0f;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        // Bug 修复 14/91 + 112/134/136：骑手坐在 bbmodel 定位器上。
        // 渲染已把网格 xz 中心对到实体原点（MotorcycleRenderer 加 translate），座位相对实体原点
        // 的本地偏移 = 定位器(0.9273,0.8125,−1.125) − 网格中心(0.9275,−0.9275) ≈ (0, 0.81, −0.2)。
        // 附着点是实体本地偏移，positionRider 不会替你旋转——偏轴的座位要随车转，
        // 照原版 Boat 的写法在覆写里自转 yRot（符号如转向时骑手滑到车头则取反）。
        return new Vec3(0.0, 0.81, -0.2).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
    }

    /** Bug 修复 134：准星拾取盒放大到车头/车尾轮区（getBoundingBox 是 final 覆写不了，用拾取半径）。 */
    @Override
    public float getPickRadius() {
        return 0.55f;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return this.position();
    }

    // Bug 修复 160：<b>不要</b>覆写 getControllingPassenger（135 修了 receiver 乘客校验但没动它，
    // 所以摩托仍不移动）。一旦返回骑手，客户端 LocalPlayer 就认定自己是控制者，每 tick 发
    // MoveVehicle 上报<b>客户端自己的滞后坐标</b>（摩托客户端只做 10-tick lerp、不本地模拟），
    // 服务端 handleMoveVehicle 判定控制者后把摩托拉回那份坐标，恰好抵消服务端 tick 的位移 →
    // WASD 完全不动。对齐 {@link RcCarEntity}：保持默认（null，客户端不具权威），位移由服务端
    // tick 驱动，客户端只发输入包。

    // ==================== 骑乘 ====================

    /**
     * 交互入口照 {@code RcCarEntity#interact}（Entity 基类，Mob 的 interact 是 final 改不动）：
     * 客户端直接回 SUCCESS 放行动画，实际挂上 / 拒绝都在服务端做。
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND || !this.getPassengers().isEmpty()) {
            return InteractionResult.PASS;
        }
        boolean canRide = MeituanRole.isMeituan(player)
                || MozzarellaConfig.get().meituanMotorcycleOthersCanRide;
        if (!canRide) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.motorcycle_meituan_only"), true);
            return InteractionResult.FAIL;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return InteractionResult.FAIL;
        }
        player.startRiding(this);
        return InteractionResult.CONSUME;
    }

    @Override
    public void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        passenger.setYRot(this.getYRot());
    }

    // ==================== tick：乘客直控 ====================

    // Bug 修复 13：骑乘输入由客户端每 tick 发包写入（1.21.1 服务端不向骑乘实体同步 xxa/zza）
    private boolean inputForward;
    private boolean inputBack;
    private boolean inputLeft;
    private boolean inputRight;

    /** 服务端收包后写入（{@code MotorcycleControlPayload} 的 receiver）。 */
    public void setRiderInput(boolean forward, boolean back, boolean left, boolean right) {
        this.inputForward = forward;
        this.inputBack = back;
        this.inputLeft = left;
        this.inputRight = right;
        this.inputFreshTicks = INPUT_TIMEOUT_TICKS;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            tickClient();
            return;
        }
        // Bug 修复 135：不再用 getControllingPassenger() 卡"必须是控制乘客"——1.21.1 原版把
        // 乘客位置由 ServiceLevel.tickPassenger 推进，服务端摩托自己 tick 时乘客列表/控制权判定
        // 与客户端发包之间若有任何一帧脱钩（断线重连、反复上下车后的状态窗口），整辆车就永久
        // 停摆且没有回退。照 RcCarEntity：tick 不看乘客，只看输入是否新鲜（5 tick 超时兜底）。
        if (inputFreshTicks > 0) {
            inputFreshTicks--;
        } else {
            inputForward = false;
            inputBack = false;
            inputLeft = false;
            inputRight = false;
        }

        // A/D 原地转车头（同轮椅的惯性手感）。Bug 修复 177：原来 A 往右转、D 往左转（反了），
        // 现在 A=左转（yaw 减）、D=右转（yaw 增）。
        if (inputLeft) {
            deltaRotation -= TURN_SPEED;
        }
        if (inputRight) {
            deltaRotation += TURN_SPEED;
        }
        this.setYRot(this.getYRot() + deltaRotation);
        this.yRotO = this.getYRot();
        deltaRotation *= 0.8f;

        // W/S 油门：前进 / 倒车，松开滑行减速（同 RcCarEntity 的物理）
        double throttle = inputForward ? 1.0 : (inputBack ? -REVERSE_FACTOR : 0);
        // 第 2 项（1.14.0.0）：骑手身上的速度效果同样放大摩托极速（速度 II → ×1.4）
        double maxSpeed = effectiveBaseSpeed();
        if (throttle != 0) {
            speed = Mth.clamp(speed + throttle * ACCELERATION, -maxSpeed * REVERSE_FACTOR, maxSpeed);
        } else {
            speed *= 0.7;
            if (Math.abs(speed) < 0.002) {
                speed = 0;
            }
        }

        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        double dx = -Mth.sin(yawRad) * speed;
        double dz = Mth.cos(yawRad) * speed;
        Vec3 motion = getDeltaMovement();
        double dy = onGround() ? Math.max(motion.y - 0.06, -0.06) : motion.y - 0.06;
        setDeltaMovement(dx, dy, dz);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) {
            speed = 0; // 撞墙停车
        }

        // Bug 176：行驶中循环播放摩托专属引擎音（替代移动时的脚步类声音）。
        // 只在服务端定点播一次（level.playSound 广播给附近的客户端），客户端不播；
        // 有乘客且纵向速度仍在行驶阈值以上才续播，下车/停稳后自然停。
        if (!getPassengers().isEmpty() && Math.abs(speed) > ENGINE_SOUND_MIN_SPEED) {
            if (--engineSoundCooldown <= 0) {
                engineSoundCooldown = ENGINE_SOUND_INTERVAL_TICKS;
                level().playSound(null, getX(), getY(), getZ(),
                        com.mozzarella.ModSounds.MEITUAN_MOTORCYCLE_MOVE,
                        net.minecraft.sounds.SoundSource.PLAYERS, ENGINE_SOUND_VOLUME, 1.0f);
            }
        } else {
            engineSoundCooldown = 0; // 停了/下车：复位，下次起步立即可以播
        }
    }

    /**
     * 本 tick 的极速上限（格/tick）。
     *
     * <p>第 2 项（1.14.0.0）：外卖员接单时身上带「速度 II」（{@code +40%}），摩托作为载具不该被落下来，
     * 所以骑手身上的 {@code MOVEMENT_SPEED} 效果同样按原版口径放大极速：
     * 每级 {@code +20%}（速度 II = 2 级 = ×1.4）。没有乘客或没有该效果时就是 {@link #BASE_SPEED}。</p>
     */
    private double effectiveBaseSpeed() {
        if (getFirstPassenger() instanceof net.minecraft.world.entity.LivingEntity rider) {
            var effect = rider.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
            if (effect != null) {
                return BASE_SPEED * (1.0 + 0.2 * (effect.getAmplifier() + 1));
            }
        }
        return BASE_SPEED;
    }

    private void tickClient() {
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, 0);
            lerpSteps--;
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = 10;
    }

    // ==================== 伤害 ====================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.isCreativePlayer() || source.is(DamageTypes.GENERIC_KILL)) {
            this.discard();
            return true;
        }
        // 打不坏：伤害转给乘客（避免摩托成为免伤掩体）
        Entity passenger = this.getFirstPassenger();
        if (passenger instanceof Player rider && rider.isAlive() && source.getEntity() != rider) {
            return rider.hurt(source, amount);
        }
        return false;
    }

    @Override
    public void kill() {
        this.remove(Entity.RemovalReason.KILLED);
    }
}
