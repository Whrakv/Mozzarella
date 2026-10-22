package com.mozzarella.entity;

import java.util.Optional;
import java.util.UUID;

import com.mozzarella.ModSounds;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.FakerDummyManager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 伪造家的【假玩家】。骨架照宿主傀戏傀儡 {@code KuiXiPuppetEntity} 改：
 * {@link PathfinderMob} + 随机游荡 + 1 点血（挨一下就散）+ 到点自然消散。
 *
 * <p>与傀儡的三处关键差异：</p>
 * <ul>
 *   <li>皮肤不是复制召唤者，而是<b>随机一名存活玩家</b>（含杀手队友），由服务端在生成时选定
 *       并通过 {@link #DATA_SKIN} 同步；渲染端据此把它画成那个人，名字牌也跟着变。</li>
 *   <li>手持物是四选一的<b>状态</b>（空手 / 刀 / 枪 / 蓄力状态刀），不是真实物品——
 *       蓄力刀在原版里没有对应物品，只能靠渲染端还原姿态，故用 {@link #DATA_HELD} 传一个枚举下标。</li>
 *   <li>手持物选到<b>冲刺蓄力刀</b>那一档时，附近有人它就举着刀冲过去
 *       （{@link FakerDummyChargeGoal}），冲到跟前停下站着——它没有任何攻击判定，
 *       这套动作纯粹是拿来吓人的。其余四档照旧只是随机游荡。</li>
 *   <li>{@link #hurt} <b>只做表现、永不掉血</b>，也<b>不</b>算被拆穿。宿主的刀和枪压根不走
 *       伤害系统（见 {@link #markHit}），能落到 hurt 上的只有左键平砍这类杀不死人的动作，
 *       所以它照着真人挨一下的样子回一份击退与红光就够了。</li>
 * </ul>
 */
public class FakerDummyEntity extends PathfinderMob {

    /** 手持物状态。顺序即 Shift+技能键的循环顺序。 */
    public static final int HELD_EMPTY = 0;
    public static final int HELD_KNIFE = 1;
    public static final int HELD_GUN = 2;
    public static final int HELD_CHARGED_KNIFE = 3;
    /**
     * 【冲刺蓄力刀】：外观与蓄力状态刀一模一样，区别在于它<b>会动</b>——
     * 附近有人就举着刀冲过去（{@link FakerDummyChargeGoal}）。
     */
    public static final int HELD_RUSH_KNIFE = 4;
    public static final int HELD_COUNT = 5;

    /** 被复制的那名玩家的 UUID，仅用于客户端渲染外观与名字。 */
    private static final EntityDataAccessor<Optional<UUID>> DATA_SKIN = SynchedEntityData.defineId(
            FakerDummyEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** 手持物状态，取值见上面的 HELD_* 常量。 */
    private static final EntityDataAccessor<Integer> DATA_HELD = SynchedEntityData.defineId(
            FakerDummyEntity.class, EntityDataSerializers.INT);
    /** 是否已经挨过打、戴上了嗤笑面具。 */
    private static final EntityDataAccessor<Boolean> DATA_MASKED = SynchedEntityData.defineId(
            FakerDummyEntity.class, EntityDataSerializers.BOOLEAN);
    /**
     * 戴的是第几张嗤笑面具（0 ~ {@link #MASK_COUNT}-1）。
     *
     * <p>必须由服务端定下来同步过去：渲染层是每帧都在跑的，在那里摇随机数会让面具每帧都在换。</p>
     */
    private static final EntityDataAccessor<Integer> DATA_MASK = SynchedEntityData.defineId(
            FakerDummyEntity.class, EntityDataSerializers.INT);

    /**
     * 「痕迹」主人（宝生玛格）的 UUID；<b>空 = 这是一具伪造家的普通假人</b>。
     *
     * <p>1.14.0.0 的【模仿·痕迹】复用这具实体：皮肤、名字牌、手持物那一整套表现都是现成的，
     * 差的只是"归谁、给谁看、打不打得到"。这一条同步字段同时回答前两个问题——
     * 客户端据此只给主人画它（见 {@code FakerDummyRenderer#shouldRender}），
     * 服务端据此把它排除在伪造家那套"挨打/挡枪/进冷却"的逻辑之外。</p>
     */
    private static final EntityDataAccessor<Optional<UUID>> DATA_TRACE_OWNER = SynchedEntityData.defineId(
            FakerDummyEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    /** 嗤笑面具的张数，对应 {@code textures/entity/faker/sneer_mask_1..N.png}，挨打时等概率抽一张。 */
    public static final int MASK_COUNT = 4;

    /** 玩家步行速度量级（Bug 修复 109：复原回最早版本 0.23——284f6eb 误降为 0.1 过慢）。 */
    private static final double BASE_SPEED = 0.23D;

    /** 召唤者（伪造家）UUID。服务端逻辑用，不需要同步。 */
    private UUID ownerUuid;

    /** 剩余存活时间（刻）。生成时按配置写入。 */
    private int remainingLifetime = 15 * 20;

    /** 挨打之后到消散之间的倒计时（刻）；-1 表示还没挨过打。 */
    private int deathDelay = -1;

    /** 动手的那个人。挨打之后到消散为止，这张脸一直冲着他。 */
    private UUID hitAttacker;

    /**
     * 伪造家是否已经对这具假人用过【欺诈】。用过之后它顶的是<b>伪造家本人</b>的脸，
     * 于是挨打与消散都换成另一套音效：这时候倒下的在旁人眼里就是那个人，
     * 再播那声轻佻的嗤笑就穿帮了。
     */
    private boolean deceived;

    public FakerDummyEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.setHealth(1.0F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1.0)
                // 48 = 冲锋触发半径的上限。这条属性不只是“看多远”：
                // PathNavigation 把它当作寻路的最大半径，留在 16 的话，
                // 把半径调到 16 以上时假人会只看得见、路却算不出来。
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.MOVEMENT_SPEED, BASE_SPEED)
                .add(Attributes.ATTACK_DAMAGE, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKIN, Optional.empty());
        builder.define(DATA_HELD, HELD_EMPTY);
        builder.define(DATA_MASKED, false);
        builder.define(DATA_MASK, 0);
        builder.define(DATA_TRACE_OWNER, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        // 冲锋排在最前：它占着 MOVE 和 LOOK 两把锁，一旦起势，游荡和张望自动让位
        this.goalSelector.addGoal(0, new FakerDummyChargeGoal(this));
        // Bug 修复 103：游荡速度系数 1.0 = 以基础移速（0.1，玩家行走速度）散步，不再打六折
        this.strollGoal = new RandomStrollGoal(this, 1.0D);
        this.goalSelector.addGoal(1, this.strollGoal);
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    /** 游荡 goal（"空手"释放后不移动：生成时按手持状态移除）。 */
    private RandomStrollGoal strollGoal;

    // ==================== 生成期设置 ====================

    /** 生成时由 {@link FakerDummyManager} 调用，一次性写入全部初始状态。 */
    public void initialize(Player owner, ServerPlayer skinOwner, int held) {
        this.ownerUuid = owner.getUUID();
        this.entityData.set(DATA_SKIN, Optional.of(skinOwner.getUUID()));
        this.entityData.set(DATA_HELD, held);
        // 1.13（伪造家调整 3）：手持状态为"空手"时释放后不移动——摘掉游荡 goal，原地站着。
        if (held == HELD_EMPTY && this.strollGoal != null) {
            this.goalSelector.removeGoal(this.strollGoal);
            this.strollGoal = null;
        }
        // 名字牌跟着皮肤主人走——远看是他的皮肤、近看是他的名字，破绽才算补齐
        // 名字牌<b>不显示</b>：宿主对局里玩家头顶本来就没有名字，假人顶一个反而是最扎眼的破绽。
        // CustomName 仍然设着——死亡/调试信息里能看出它冒充的是谁，但不画出来。
        this.setCustomName(skinOwner.getName().copy());
        this.setCustomNameVisible(false);
        // 手里拿的是<b>真</b>物品：手持物层照原样画，宿主判定"是不是举着枪"读的也是它
        this.setItemInHand(InteractionHand.MAIN_HAND, heldStack(held));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        keepChargingKnife();
        MozzarellaConfig cfg = MozzarellaConfig.get();
        this.remainingLifetime = Math.max(1, cfg.fakerDummyLifetimeSeconds) * 20;
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(BASE_SPEED * Math.max(10, cfg.fakerDummySpeedPercent) / 100.0);
        }
    }

    /** 四选一的手持物对应的真实物品。蓄力刀在物品层面就是刀，区别只在手臂姿势。 */
    private static ItemStack heldStack(int held) {
        return switch (held) {
            case HELD_KNIFE, HELD_CHARGED_KNIFE, HELD_RUSH_KNIFE -> TMMItems.KNIFE.getDefaultInstance();
            case HELD_GUN -> TMMItems.REVOLVER.getDefaultInstance();
            default -> ItemStack.EMPTY;
        };
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    // ==================== 「痕迹」模式（宝生玛格【模仿·痕迹】） ====================

    /**
     * 把这具假人变成宝生玛格留下的「痕迹」：归她所有、只有她能看见、直觉能透视边框。
     *
     * <p>与伪造家的普通假人的差别全部落在这一条同步字段与下面几个覆写上：
     * 不移动（{@code setNoAi} + 清掉游荡 goal 之外还停了导航）、无重力无碰撞、
     * 不可伤害、<b>不可被点选</b>（{@link #isPickable()}——刀枪斧箭的射线全都要过这一关，
     * 所以它连"打得到"这件事都不成立），以及寿命到点<b>无声无息</b>地消失
     * （{@link #disappear()} 那声末影人传送音是伪造家的标识，痕迹不能借用）。</p>
     *
     * @param margoUuid     留痕的宝生玛格
     * @param lifetimeTicks 存续刻数
     */
    public void makeTrace(UUID margoUuid, int lifetimeTicks) {
        this.entityData.set(DATA_TRACE_OWNER, Optional.ofNullable(margoUuid));
        this.remainingLifetime = Math.max(1, lifetimeTicks);
        // 站定不动：停导航、清速度，再摘掉 AI 与重力——它就是一尊立在那儿的影像
        if (this.strollGoal != null) {
            this.goalSelector.removeGoal(this.strollGoal);
            this.strollGoal = null;
        }
        this.setNoAi(true);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.setInvulnerable(true);
        this.getNavigation().stop();
        this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }

    /** 是不是宝生玛格的「痕迹」（而不是伪造家的假玩家）。 */
    public boolean isTrace() {
        return this.entityData.get(DATA_TRACE_OWNER).isPresent();
    }

    /** 「痕迹」的主人；普通假人返回 null。 */
    public UUID getTraceOwner() {
        return this.entityData.get(DATA_TRACE_OWNER).orElse(null);
    }

    /**
     * 打不打得中：痕迹一律返回 false。
     *
     * <p>原版 {@code ProjectileUtil} 挑实体时先问这一条，宿主的刀 / 枪 / 狙 / 消防斧
     * 以及我方 {@code FakerDummyTargeting} 那条"再朝视线射一次"的兜底全都要经过它，
     * 所以痕迹对所有人（包括把它画出来的宝生玛格自己）都是打不中的。
     * 投稿表里"无法伤害"这条要求就这么一条落地。</p>
     */
    @Override
    public boolean isPickable() {
        return !isTrace() && super.isPickable();
    }

    /** 痕迹消失：不播任何音效，也不去动伪造家的那套状态（{@link FakerDummyManager} 不掺和）。 */
    private void vanishQuietly() {
        this.discard();
    }

    /** 被复制的玩家 UUID；渲染端据此取皮肤与名字。 */
    public UUID getSkinUuid() {
        return this.entityData.get(DATA_SKIN).orElse(null);
    }

    public int getHeld() {
        return this.entityData.get(DATA_HELD);
    }

    public boolean isMasked() {
        return this.entityData.get(DATA_MASKED);
    }

    /** 戴的是第几张嗤笑面具（0 ~ {@link #MASK_COUNT}-1）。渲染层据此取贴图。 */
    public int getMaskVariant() {
        return Math.floorMod(this.entityData.get(DATA_MASK), MASK_COUNT);
    }

    /**
     * 【欺诈】用过之后由 {@code DeceptionItem} 打上。只影响音效，不参与任何判定——
     * 这具假人从此顶的是伪造家本人的脸，挨打时旁人以为倒下的就是他，
     * 那声轻佻的嗤笑得换成另一套。
     */
    public void markDeceived() {
        this.deceived = true;
    }

    public boolean isDeceived() {
        return this.deceived;
    }

    /** 是不是已经挨过打、正在等消散。冲锋 goal 据此收手——都要散了就别再追人了。 */
    public boolean isDying() {
        return deathDelay >= 0;
    }

    /** 【欺诈】用：把这具假人的皮肤换成另一个人（换位换皮是双向的）。 */
    public void setSkinUuid(UUID uuid) {
        this.entityData.set(DATA_SKIN, Optional.ofNullable(uuid));
    }

    // ==================== 生命周期 ====================

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        keepChargingKnife();

        // 【痕迹】：只有"寿命到点"与"主人掉线"两条退场路径，其余全都不参与
        // （不冲锋、不挨打、不叫唤，也不进伪造家的冷却）。
        // 第 111 项：主人**死了**不再收回——她变成旁观者/创造模式后仍然要能看见自己留下的痕迹。
        if (isTrace()) {
            if (--remainingLifetime <= 0) {
                vanishQuietly();
                return;
            }
            if (remainingLifetime % 20 == 0 && this.level() instanceof ServerLevel traceLevel) {
                Player traceOwner = getTraceOwner() == null ? null
                        : traceLevel.getPlayerByUUID(getTraceOwner());
                if (traceOwner == null) { // 掉线才收；死亡（旁观）留着
                    vanishQuietly();
                }
            }
            return;
        }

        // 挨过打：定在原地等消散，好让被罚盯着看的人真的看得到那张脸
        if (deathDelay >= 0) {
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            // 每刻都转一次：super.tick() 里的随机张望 goal 会把头拧回去，
            // 我们排在它后面，所以最后一句话是我们说的。
            faceAttacker();
            if (--deathDelay <= 0) {
                disappear();
            }
            return;
        }

        if (--remainingLifetime <= 0) {
            disappear();
            return;
        }

        // 召唤者倒下 / 掉线 → 假人一并消失（裁定 7）
        if (remainingLifetime % 20 == 0 && this.level() instanceof ServerLevel serverLevel) {
            Player owner = ownerUuid == null ? null : serverLevel.getPlayerByUUID(ownerUuid);
            if (owner == null || !owner.isAlive()) {
                disappear();
            }
        }
    }

    /**
     * 挨打的统一入口：戴上嗤笑面具、停下、开始 1.5 秒倒计时，
     * 并把动手的人交给 {@link FakerDummyManager} 施加"视野拉近 + 锁死在它脸上"的惩罚。
     *
     * <p>之所以要有这么一个公开方法而不是只靠 {@link #hurt}：宿主的刀和枪<b>根本不走伤害系统</b>。
     * 刀的射线（{@code KnifeItem#getKnifeTarget}）只认 {@code instanceof Player}，
     * 命中后走 {@code KnifeStabPayload} 直接 {@code killPlayer}；枪同理。
     * 所以假人得由我方的 {@code FakerDummyHittable*Mixin} 把它塞进那两条射线的白名单，
     * 再由 {@code FakerDummyHit*Mixin} 在服务端收包时调到这里来——
     * 全程不产生一点"伤害"，这正好就是"打假玩家不算击杀"那条裁定天然成立的原因。</p>
     *
     * @return 这一下是否真的打中了（重复打同一具已经在消散的假人返回 false）
     */
    public boolean markHit(ServerPlayer attacker) {
        if (this.level().isClientSide || deathDelay >= 0 || this.isRemoved() || isTrace()) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        this.entityData.set(DATA_MASKED, true);
        this.entityData.set(DATA_MASK, this.random.nextInt(MASK_COUNT));
        this.deathDelay = Math.max(1, cfg.fakerDummyDeathDelayTicks);
        this.level().playSound(null, this.blockPosition(),
                deceived ? ModSounds.FAKER_DECEPTION_HIT : ModSounds.FAKER_SNEER,
                SoundSource.HOSTILE, 0.9F, 1.0F);
        if (attacker != null) {
            // 这张脸从现在起一直冲着动手的人——他被锁住视线盯着看的，正是这张脸。
            this.hitAttacker = attacker.getUUID();
            faceAttacker();
            int darkSeconds = Math.max(0, cfg.fakerDummyDarknessSeconds);
            if (darkSeconds > 0) {
                // showParticles = false、showIcon = true：黑暗本来就没有粒子，图标留着让人知道自己中了什么。
                attacker.addEffect(new MobEffectInstance(MobEffects.DARKNESS, darkSeconds * 20, 0,
                        false, false, true));
            }
            FakerDummyManager.onDummyHit(this, attacker, deathDelay);
        }
        return true;
    }

    /**
     * 走原版伤害系统的那一路：左键平砍、球棒、爆炸、摔落等。<b>只做表现，不掉血、不会死</b>。
     *
     * <p><b>这里不调 {@link #markHit}。</b>拆穿假人只认"能杀人的那一下"：右键蓄力刀
     * （{@code KnifeStabPayload}）、枪、消防斧、大剑。左键平砍在这个游戏里对真人本来就
     * 杀不死人，落到假人身上自然也只该把它推开——否则一次白嫖的左键就能免费验明真假，
     * 与大剑那条"蓄力不足同样劈不动它"是同一条道理。</p>
     *
     * <p>返回值从 1.9.11.4 起改成 <b>true</b>：原版 {@code Player#attack} 只在打中时才播
     * 那记结实的击打声，返回 false 会换成"没打着"的空挥声——真人一刀假人一刀，声音两个样，
     * 光凭耳朵就能认出来。刀在宿主那儿本来就没耐久（{@code TMMItems.KNIFE} 只设了
     * {@code stacksTo(1)}），返回 true 也不会有别的副作用。</p>
     *
     * <p>红光与受击声原本是 {@code LivingEntity#hurt} 里做的，被我们整个拦下了，
     * 所以在这儿自己补；{@code Player#attack} 只在冲刺或击退附魔时才额外加力，
     * 平砍那 0.4 的基础击退也在被拦掉的那半边，一并补上。</p>
     */
    @Override
    public boolean hurt(DamageSource damageSource, float amount) {
        if (this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        // 受击无敌帧照抄原版（真人也是 10 tick）：不然连点鼠标会把它一路推走，反倒不像个人。
        if (this.invulnerableTime > 0) {
            return false;
        }
        this.invulnerableTime = 10;
        this.level().broadcastDamageEvent(this, damageSource);
        if (damageSource.getEntity() instanceof LivingEntity attacker) {
            this.knockback(0.4, attacker.getX() - this.getX(), attacker.getZ() - this.getZ());
            // 原版靠这面旗子把速度变化同步给客户端；不立它，击退只在服务端发生。
            this.hurtMarked = true;
        }
        return true;
    }

    /**
     * 挨打的声音用真人的那一条。假人本来就是拿来冒充人的，左键砍上去要是没声、
     * 或者响的是别的怪物，等于自己报了家门。
     */
    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.PLAYER_HURT;
    }

    /** 把脸（连带身子）转向动手的那个人；人不在了就不动。 */
    private void faceAttacker() {
        if (hitAttacker == null || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        Player attacker = level.getPlayerByUUID(hitAttacker);
        if (attacker == null) {
            return;
        }
        double dx = attacker.getX() - this.getX();
        double dz = attacker.getZ() - this.getZ();
        double dy = attacker.getEyeY() - this.getEyeY();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot(pitch);
    }

    /**
     * 「蓄力状态刀」与「冲刺蓄力刀」两档：让假人<b>真的一直在使用手上的刀</b>。
     *
     * <p>这才是真玩家蓄力时走的那条路——宿主 {@code KnifeItem#getUseAnimation()} 是
     * {@code UseAnim.SPEAR}，原版 {@code PlayerRenderer.getArmPose} 见到「正在使用 + SPEAR」
     * 就给 {@code ArmPose.THROW_SPEAR}，也就是举刀待捅的姿势。走这条路的好处是
     * 「正在使用物品」这个标志是<b>原版自己同步的</b>（LivingEntity 的通用 flags），
     * 不依赖我们自定义的同步字段，渲染端拿到的东西和看真玩家时一模一样。</p>
     *
     * <p>刀的使用时长只有 110 刻，短于假人的寿命，所以快用完时重新起一次。
     * 用 {@code stopUsingItem} 而不是让它自然结束——自然结束会走物品的完成逻辑，
     * 虽然宿主那份对非玩家会直接返回，但没必要去趟这趟浑水。</p>
     */
    private void keepChargingKnife() {
        int held = getHeld();
        if ((held != HELD_CHARGED_KNIFE && held != HELD_RUSH_KNIFE) || getMainHandItem().isEmpty()) {
            return;
        }
        if (this.isUsingItem() && this.getUseItemRemainingTicks() > 20) {
            return;
        }
        this.stopUsingItem();
        this.startUsingItem(InteractionHand.MAIN_HAND);
    }

    /**
     * 消散：一声末影人传送音，然后就没了。
     *
     * <p>用过【欺诈】的那具例外——它顶着伪造家的脸，寿命到点自然消散时播那四条专属音之一。
     * 但如果它是<b>挨打</b>散的，就什么也不补：挨打的那一刻已经放过一条 7 秒多的惨叫，
     * 1.5 秒后再叠一条消散音只会糊成一团。</p>
     */
    public void disappear() {
        if (this.level().isClientSide) {
            return;
        }
        if (deceived) {
            if (!isMasked()) {
                this.level().playSound(null, this.blockPosition(), ModSounds.FAKER_DECEPTION_VANISH,
                        SoundSource.HOSTILE, 0.9F, 1.0F);
            }
        } else {
            this.level().playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.HOSTILE, 0.5F, 1.5F);
        }
        this.discard();
        // Bug 修复 120：假人消失 → 【伪造】进入冷却（存在假人期间技能被 requestSpawn 拦死，
        // 冷却也只在消失后才开始走）。
        if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.mozzarella.role.FakerDummyManager.onDummyGone(serverLevel, this.ownerUuid);
        }
    }

    // ==================== 杂项：不参与世界的其它规则 ====================

    /**
     * <b>实心</b>：走不过去，只能绕开。这才是这局游戏里"人挡路"的实现方式。
     *
     * <p>列车模组把玩家之间改成了<b>硬碰撞</b>——它 {@code @WrapMethod} 了
     * {@code Entity#canCollideWith}，对局进行中两名玩家互相返回 true——而不是原版那种
     * 先挤在一起再互相推开。所以在这局游戏里谁也推不动谁，只是谁也挤不进谁。
     * 假人要像个人，就得走同一条路：原版算移动时问的是被撞那位的本方法，这里点头，
     * 玩家就会实实在在被它挡住。</p>
     *
     * <p>1.9.12.0 最初动的是 {@link #isPushable()}，那是原版推挤的那一套，在这局游戏里
     * 根本不是"挡路"的实现，所以照样穿身而过。</p>
     */
    @Override
    public boolean canBeCollidedWith() {
        // 「痕迹」例外：投稿表要求它"无碰撞体积"，所以它不参与别人的移动碰撞
        return !isTrace();
    }

    /**
     * 与真人一致（{@code LivingEntity} 本来就返回 true，这里只是把它写明）。
     * 有了上面那条硬碰撞，正常情况下没人挤得进它身体，这条只在万一重叠时（比如假人
     * 正好生成在某人身上）把两边分开。
     */
    @Override
    public boolean isPushable() {
        return !isTrace();
    }

    @Override
    protected boolean canRide(Entity entity) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }

    /** 存档字段。假人本不该跨存档存在，但对局中途保存/加载时得能原样恢复。 */
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUuid != null) {
            tag.putUUID("FakerOwner", ownerUuid);
        }
        UUID skin = getSkinUuid();
        if (skin != null) {
            tag.putUUID("FakerSkin", skin);
        }
        tag.putInt("FakerHeld", getHeld());
        tag.putBoolean("FakerMasked", isMasked());
        tag.putInt("FakerMask", getMaskVariant());
        tag.putInt("FakerLifetime", remainingLifetime);
        tag.putInt("FakerDeathDelay", deathDelay);
        tag.putBoolean("FakerDeceived", deceived);
        if (hitAttacker != null) {
            tag.putUUID("FakerHitBy", hitAttacker);
        }
        if (getTraceOwner() != null) {
            tag.putUUID("MargoTraceOwner", getTraceOwner());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("FakerOwner")) {
            ownerUuid = tag.getUUID("FakerOwner");
        }
        if (tag.hasUUID("FakerSkin")) {
            this.entityData.set(DATA_SKIN, Optional.of(tag.getUUID("FakerSkin")));
        }
        this.entityData.set(DATA_HELD, tag.getInt("FakerHeld"));
        this.entityData.set(DATA_MASKED, tag.getBoolean("FakerMasked"));
        this.entityData.set(DATA_MASK, tag.getInt("FakerMask"));
        remainingLifetime = tag.getInt("FakerLifetime");
        deathDelay = tag.contains("FakerDeathDelay") ? tag.getInt("FakerDeathDelay") : -1;
        deceived = tag.getBoolean("FakerDeceived");
        if (tag.hasUUID("FakerHitBy")) {
            hitAttacker = tag.getUUID("FakerHitBy");
        }
        if (tag.hasUUID("MargoTraceOwner")) {
            UUID owner = tag.getUUID("MargoTraceOwner");
            this.entityData.set(DATA_TRACE_OWNER, Optional.of(owner));
            this.setNoAi(true);
            this.setNoGravity(true);
            this.noPhysics = true;
            this.setInvulnerable(true);
        }
    }
}
