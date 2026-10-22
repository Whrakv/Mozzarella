package com.mozzarella.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.RcControlPayload;
import com.mozzarella.rccar.RcCarControlManager;

import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 【“镜头”小车】实体——图片里的四轮侦察机器人。玩家可以：
 * <ul>
 *   <li><b>遥控</b>：手持摄影车遥控器右键开始遥控（视角切到车上第一人称），W/S 前进后退、A/D 转向，
 *       左键拍照、右键自爆、Shift 退出（见 {@link RcCarControlManager}）；</li>
 *   <li><b>骑乘</b>：空手右键坐上去，同一套输入包驱动（骑乘时视角不变，Shift 下车）；</li>
 *   <li><b>收回</b>：主人潜行+右键收回成物品。</li>
 * </ul>
 *
 * <p><b>一击即碎</b>：任何玩家攻击一下就摧毁（金属碎裂音效+铁块碎粒），物品不返还。
 * 移动是坦克式：A/D 原地转向、W/S 沿车头方向走，能爬 1 格台阶（跟得上火车地图的楼梯）。
 * 拍照/自爆的击杀归属都算遥控者，自爆走 {@code general_attack} death reason 以触发宿主的
 * 误杀自尽（小脑）惩罚，参考 {@code GreatswordItem}。</p>
 */
public class RcCarEntity extends Entity {

    /** 自爆击杀的 death reason：path 必须是 general_attack，见 GreatswordItem 同名常量的注释。 */
    private static final ResourceLocation DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "general_attack");

    /** 每 tick 转向角速度（度）。 */
    private static final float TURN_SPEED = 5.0f;
    /** 满油门速度（格/tick），实际乘以配置的速度百分比。 */
    private static final double BASE_SPEED = 0.22;
    /** 倒车相对前进的速度比例。 */
    private static final double REVERSE_FACTOR = 0.6;
    /** 拍照间隔（tick）。 */
    private static final int PHOTO_COOLDOWN_TICKS = 20;
    /** 输入包超时：这么多 tick 没收到新输入就当松开了所有键。 */
    private static final int INPUT_TIMEOUT_TICKS = 5;

    private UUID ownerUUID;
    /** 最近一次收到的移动位（{@link RcControlPayload} 的 BIT_*），服务端专用。 */
    private int inputBits;
    private int inputFreshTicks;
    private int photoCooldown;
    private double speed;
    /** 骑乘销毁倒计时（tick）：-1 = 未触发；首次有人骑上后开始（可配开关+时长），到 0 销毁。 */
    private int rideDespawnTicks = -1;

    // ---- 客户端插值（非生物实体没有默认平滑，参考 Boat 的 lerp 步进）----
    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;

    // ---- 客户端车轮滚动动画 ----
    public float wheelRot;
    public float wheelRotO;

    /** 摄影车内暂存的照片（拍照后存于此，由稀音 Shift+右键取出）。 */
    private final List<ItemStack> storedPhotos = new ArrayList<>();

    public RcCarEntity(EntityType<? extends RcCarEntity> type, Level level) {
        super(type, level);
    }

    public void setOwner(Player player) {
        this.ownerUUID = player.getUUID();
    }

    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    public boolean isOwner(Player player) {
        return ownerUUID != null && ownerUUID.equals(player.getUUID());
    }

    // ==================== 基础属性 ====================

    /** 剩余相纸数（同步给客户端：遥控 HUD 显示）。位置/朝向走原版实体同步，车轮动画客户端自算。 */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_FILM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RcCarEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    /** 车内暂存照片数（同步给客户端）。 */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_STORED_PHOTOS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RcCarEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DATA_FILM, 0);
        builder.define(DATA_STORED_PHOTOS, 0);
    }

    /** 剩余相纸数（客户端 HUD 也读这里）。 */
    public int getFilm() {
        return entityData.get(DATA_FILM);
    }

    private void setFilm(int film) {
        entityData.set(DATA_FILM, Math.max(0, film));
    }

    @Override
    public boolean canBeCollidedWith() {
        return true; // 像船一样是实心的，可以站上去/挡路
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
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0.0, dimensions.height() - 0.05, 0.0);
    }

    // ==================== 一击即碎 ====================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isRemoved()) {
            return false;
        }
        // 只有"被打"会碎（玩家/生物攻击、投射物），环境伤害（火/仙人掌等）不拆车
        if (source.getEntity() == null) {
            return false;
        }
        // 第 169 项（用户 9/30）：**车上的人不算**——骑在车上左键不该把车拆了（自己拆自己太蠢），
        // 遥控模式下左键本来就是拍照，走不到这里。
        if (source.getEntity() instanceof Player attacker && isRiddenBy(attacker)) {
            return false;
        }
        destroyCar();
        return true;
    }

    /** 这名玩家是不是正骑着这辆车（第 169 项：乘客被排除在"可拆车"之外）。 */
    public boolean isRiddenBy(Player player) {
        return player != null && player.getVehicle() == this;
    }

    /** 摧毁：金属碎裂音效 + 铁块碎粒，结束遥控会话，不掉落物品。被打坏时通知主人（稀音被动，对所有主人生效）。 */
    public void destroyCar() {
        destroyCar("message.mozzarella.rc_car.destroyed_notify");
    }

    /** @param notifyKey 给主人的通知文本 key（菜单栏上方标题提示，不含坐标），null = 不通知 */
    public void destroyCar(String notifyKey) {
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.IRON_GOLEM_DEATH, SoundSource.NEUTRAL, 0.7f, 1.5f);
            serverLevel.sendParticles(
                    new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                            net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState()),
                    getX(), getY() + 0.4, getZ(), 24, 0.3, 0.3, 0.3, 0.05);
            notifyOwner(serverLevel, notifyKey);
            RcCarControlManager.onCarRemoved(this);
        }
        discard();
    }

    private void notifyOwner(ServerLevel serverLevel, String notifyKey) {
        if (notifyKey == null || ownerUUID == null || serverLevel.getServer() == null) {
            return;
        }
        ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner != null) {
            // 菜单栏上方标题提示（actionbar），不带坐标——坐标会泄露破坏发生地，也刷屏
            owner.displayClientMessage(Component.translatable(notifyKey), true);
        }
    }

    // ==================== 交互：装填相纸 / 骑乘 / 收回 ====================

    /** 可装填的相纸（拍立得附属的彩色相纸，含高感光度变体）。 */
    private static boolean isColorSlide(ItemStack stack) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("exposure_polaroid")
                && (id.getPath().equals("instant_color_slide")
                        || id.getPath().equals("high_sensitivity_instant_color_slide"));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // 手持彩色相纸（且非潜行，潜行留给主人收回）：装填，一张一格，装满为止
        ItemStack held = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() && isColorSlide(held)) {
            int capacity = Math.max(1, MozzarellaConfig.get().rcCarFilmCapacity);
            if (getFilm() >= capacity) {
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.rc_car.film_full", capacity), true);
                return InteractionResult.CONSUME;
            }
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            setFilm(getFilm() + 1);
            playSound(SoundEvents.ITEM_FRAME_ADD_ITEM, 0.8f, 1.4f);
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.film_loaded", getFilm(), capacity), true);
            return InteractionResult.CONSUME;
        }
        // 潜行右键收回已移除（作者确认）：收回改走稀音主动技能【回收】，见 SceneLogic
        // Shift+右键取出照片：仅稀音可取出（可配例外）
        if (player.isSecondaryUseActive()) {
            if (!storedPhotos.isEmpty()) {
                boolean canRetrieve = com.mozzarella.role.SceneLogic.isScenePlayer(player)
                        || MozzarellaConfig.get().rcCarAllowOthersRetrievePhoto;
                if (!canRetrieve) {
                    player.displayClientMessage(
                            Component.translatable("message.mozzarella.rc_car.no_retrieve_role"), true);
                    return InteractionResult.FAIL;
                }
                ItemStack photo = storedPhotos.remove(storedPhotos.size() - 1);
                entityData.set(DATA_STORED_PHOTOS, storedPhotos.size());
                if (!player.getInventory().add(photo)) {
                    player.drop(photo, false);
                }
                playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8f, 1.0f);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        if (getPassengers().isEmpty() && !player.isSecondaryUseActive()) {
            // 非稀音职业能否骑乘（可配，默认允许）；对局未开始时不设限
            if (!MozzarellaConfig.get().rcCarAllowNonSceneRide
                    && level() instanceof ServerLevel serverLevel
                    && io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(serverLevel).isRunning()
                    && !com.mozzarella.role.SceneLogic.isScenePlayer(player)) {
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.rc_car.no_ride_role"), true);
                return InteractionResult.FAIL;
            }
            player.startRiding(this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    // ==================== 输入与移动 ====================

    /**
     * 接收一份驾驶输入（遥控者或骑乘者发来，已由 {@link RcCarControlManager} 校验身份）。
     * 动作位（拍照/自爆）在这里立即执行，移动位存起来由 {@link #tick()} 逐 tick 消化。
     */
    public void acceptInput(ServerPlayer driver, int bits) {
        this.inputBits = bits;
        this.inputFreshTicks = INPUT_TIMEOUT_TICKS;
        if ((bits & RcControlPayload.BIT_PHOTO) != 0) {
            takePhoto(driver);
        }
        if ((bits & RcControlPayload.BIT_DETONATE) != 0) {
            detonate(driver);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            tickClient();
            return;
        }
        if (photoCooldown > 0) {
            photoCooldown--;
        }
        tickRideDespawn();
        if (isRemoved()) {
            return;
        }
        if (inputFreshTicks > 0) {
            inputFreshTicks--;
        } else {
            inputBits = 0;
        }

        boolean forward = (inputBits & RcControlPayload.BIT_FORWARD) != 0;
        boolean back = (inputBits & RcControlPayload.BIT_BACK) != 0;
        boolean left = (inputBits & RcControlPayload.BIT_LEFT) != 0;
        boolean right = (inputBits & RcControlPayload.BIT_RIGHT) != 0;

        // 坦克式转向：A/D 原地转
        float turn = (right ? 1 : 0) - (left ? 1 : 0);
        if (turn != 0) {
            setYRot(getYRot() + turn * TURN_SPEED);
        }

        // 油门：W 前进 / S 倒车，松开滑行减速
        double maxSpeed = BASE_SPEED * Math.max(10, MozzarellaConfig.get().rcCarSpeedPct) / 100.0;
        double throttle = (forward ? 1 : 0) - (back ? REVERSE_FACTOR : 0);
        if (throttle != 0) {
            speed = Mth.clamp(speed + throttle * 0.04, -maxSpeed * REVERSE_FACTOR, maxSpeed);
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
    }

    /**
     * 骑乘销毁（稀音投稿：骑乘是一次性机动）：开关可配。首次有人骑上后开始计时（默认 30s 可配），
     * 只累计有人骑乘的时间（1.6.19.0 起，下车暂停走表），最后 10 秒每秒向乘客 actionbar 报时，
     * 归零销毁（通知主人）。
     */
    private void tickRideDespawn() {
        if (rideDespawnTicks < 0) {
            if (MozzarellaConfig.get().rcCarRideDespawn && !getPassengers().isEmpty()) {
                rideDespawnTicks = Math.max(5, MozzarellaConfig.get().rcCarRideDespawnSeconds) * 20;
            }
            return;
        }
        if (getPassengers().isEmpty()) {
            return; // 累计骑乘时长：没人骑时暂停
        }
        rideDespawnTicks--;
        if (rideDespawnTicks <= 0) {
            destroyCar("message.mozzarella.rc_car.despawn_notify");
            return;
        }
        if (rideDespawnTicks <= 200 && rideDespawnTicks % 20 == 0) {
            Component warn = Component.translatable("message.mozzarella.rc_car.despawn_countdown",
                    rideDespawnTicks / 20);
            for (Entity passenger : getPassengers()) {
                if (passenger instanceof ServerPlayer sp) {
                    sp.displayClientMessage(warn, true);
                }
            }
        }
    }

    /** 客户端：位置/朝向插值 + 车轮滚动动画。 */
    private void tickClient() {
        wheelRotO = wheelRot;
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, 0);
            lerpSteps--;
        }
        // 用实际水平位移换算车轮转角（轮径约 0.31 格 → 周长 ~0.98，一格 ≈ 2π rad/0.98 ≈ 6.4 rad）
        double moved = Math.sqrt(Math.pow(getX() - xo, 2) + Math.pow(getZ() - zo, 2));
        // 倒车时车轮反转：位移方向与车头方向点积判定
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        double dot = (getX() - xo) * -Mth.sin(yawRad) + (getZ() - zo) * Mth.cos(yawRad);
        wheelRot += (float) (moved * 6.4) * (dot < 0 ? -1 : 1);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = 10;
    }

    @Override
    public float maxUpStep() {
        return 1.0f; // 能爬一格台阶，跟得上地图里的楼梯
    }

    // ==================== 拍照（对接 Exposure 真实成像）====================

    /**
     * 拍照：消耗 1 张相纸，走 Exposure（拾光定影）的成像管线拍出<b>真实可查看的照片</b>——
     * 服务端登记曝光 id 并发 {@code CaptureStartS2CP}（用 {@code EXPOSE_COMMAND} 截屏模板，自带
     * hideGui，且 cameraHolderId 显式指定为小车实体、保证拍的是摄影车镜头视角而非稀音本体站位，
     * 见方法内注释），客户端截屏调色后回传，服务端在回执回调里把
     * 【照片】（{@code exposure:photograph}）塞进遥控者背包。做法照抄 Exposure 自己的
     * {@code /exposure expose} 指令实现（ExposeCommand）。
     *
     * <p>没有相纸拍不了：手持拍立得彩色相纸右键摄影车装填（见 {@link #interact}）。
     * 快门音效 + 闪光粒子在车的位置播放，附近玩家可感知（暴露位置的代价）。</p>
     */
    public void takePhoto(ServerPlayer photographer) {
        if (photoCooldown > 0 || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        photoCooldown = PHOTO_COOLDOWN_TICKS;

        if (getFilm() <= 0) {
            photographer.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8f, 1.4f);
            photographer.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.no_film"), true);
            return;
        }
        setFilm(getFilm() - 1);

        // 快门 + 闪光（在车的位置，周围玩家可见可闻）
        Vec3 eye = getEyePosition();
        serverLevel.playSound(null, getX(), getY(), getZ(),
                SoundEvents.SPYGLASS_USE, SoundSource.NEUTRAL, 1.0f, 1.6f);
        serverLevel.sendParticles(ParticleTypes.FLASH, eye.x, eye.y, eye.z, 1, 0, 0, 0, 0);

        // Exposure 成像：登记曝光 id → 客户端截屏回传 → 回调里发照片
        String exposureId = io.github.mortuusars.exposure.world.level.storage.ExposureIdentifier
                .createId(photographer, "rc_car");
        io.github.mortuusars.exposure.ExposureServer.exposureRepository().expect(
                photographer, exposureId, (player, id) -> {
                    var frame = io.github.mortuusars.exposure.world.camera.frame.Frame.EMPTY.toMutable()
                            .setIdentifier(io.github.mortuusars.exposure.world.level.storage.ExposureIdentifier.id(id))
                            .setType(io.github.mortuusars.exposure.world.camera.ExposureType.COLOR)
                            .setPhotographer(new io.github.mortuusars.exposure.world.camera.frame.Photographer(
                                    (io.github.mortuusars.exposure.world.entity.CameraHolder) player))
                            .toImmutable();
                io.github.mortuusars.exposure.ExposureServer.frameHistory().add(player, frame);

                ItemStack photo = new ItemStack(
                        io.github.mortuusars.exposure.Exposure.Items.PHOTOGRAPH.get());
                photo.set(io.github.mortuusars.exposure.Exposure.DataComponents.PHOTOGRAPH_FRAME, frame);
                storedPhotos.add(photo);
                entityData.set(DATA_STORED_PHOTOS, storedPhotos.size());
                photographer.displayClientMessage(
                        Component.translatable("message.mozzarella.rc_car.photo_taken"), true);
                });
        // cameraHolderId 必须显式指定为小车：EXPOSE_COMMAND 模板截屏前会把相机切到该实体，
        // 缺省回落到玩家本体，而成像是后台离屏重渲染一帧（不是抓当前屏幕），不指定就会拍成
        // 稀音站位视角而非摄影车镜头（1.6.13.1 修复）。Builder 不收非 CameraHolder 实体，
        // 走 record 规范构造器带上车的实体 id，其余字段沿用 Builder 默认值。
        var base = new io.github.mortuusars.exposure.world.camera.capture.CaptureParameters
                .Builder(exposureId).build();
        var params = new io.github.mortuusars.exposure.world.camera.capture.CaptureParameters(
                base.exposureId(), base.cameraId(), java.util.Optional.of(getId()),
                base.fov(), base.cropFactor(), base.filter(), base.projection(),
                base.singleChannel(), base.filmProperties(), base.extraData());
        io.github.mortuusars.exposure.network.Packets.sendToClient(
                new io.github.mortuusars.exposure.network.packet.clientbound.CaptureStartS2CP(
                        io.github.mortuusars.exposure.world.camera.capture.CaptureType.EXPOSE_COMMAND, params),
                photographer);
    }

    // ==================== 自爆 ====================

    /**
     * 自爆：爆炸视效+音效（不破坏方块、不走原版伤害），击杀半径内所有存活玩家，
     * 击杀者记为遥控者（走 general_attack，误杀会触发小脑惩罚）。车随之消失。
     */
    public void detonate(ServerPlayer detonator) {
        if (!(level() instanceof ServerLevel serverLevel) || isRemoved()) {
            return;
        }
        double radius = Math.max(1, MozzarellaConfig.get().rcCarDetonateRadiusBlocks);

        serverLevel.playSound(null, getX(), getY(), getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0f, 1.0f);
        serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                getX(), getY() + 0.4, getZ(), 1, 0, 0, 0, 0);

        // 能否击杀可配（默认开）：关闭时只有爆炸声光，起吓唬/信号作用
        boolean lethal = MozzarellaConfig.get().rcCarDetonateLethal;
        for (ServerPlayer target : serverLevel.players()) {
            if (lethal && target != detonator
                    && GameUtils.isPlayerAliveAndSurvival(target)
                    && target.distanceToSqr(this) <= radius * radius) {
                GameUtils.killPlayer(target, true, detonator, DEATH_REASON);
            }
        }
        RcCarControlManager.onCarRemoved(this);
        discard();
    }

    // ==================== 存档 ====================

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            ownerUUID = tag.getUUID("Owner");
        }
        setFilm(tag.getInt("Film"));
        rideDespawnTicks = tag.contains("RideDespawn") ? tag.getInt("RideDespawn") : -1;
        storedPhotos.clear();
        if (tag.contains("StoredPhotos", Tag.TAG_LIST)) {
            ListTag list = tag.getList("StoredPhotos", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag itemTag = list.getCompound(i);
                storedPhotos.add(ItemStack.parseOptional(level().registryAccess(), itemTag));
            }
        }
        entityData.set(DATA_STORED_PHOTOS, storedPhotos.size());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerUUID != null) {
            tag.putUUID("Owner", ownerUUID);
        }
        tag.putInt("Film", getFilm());
        tag.putInt("RideDespawn", rideDespawnTicks);
        if (!storedPhotos.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack photo : storedPhotos) {
                list.add(photo.save(level().registryAccess()));
            }
            tag.put("StoredPhotos", list);
        }
    }
}
