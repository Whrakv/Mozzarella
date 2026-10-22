package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.JudasMarkSyncPayload;
import com.mozzarella.network.JudasShadowStatePayload;

import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.packet.CreateClientSmokeAreaPacket;

/**
 * 堕化犹大的【遁入暗影】形态与暗影标记系统。
 *
 * <p><b>为什么用爬行姿势而不是改碰撞箱</b>：投稿要的是"模型消失、只有打中地上的影子才伤得到他"。
 * 直接改 {@code Entity#getBoundingBox} 会牵连移动碰撞、方块挤压、窒息判定，宿主自己在
 * {@code PlayerNoBoxMixin} 里试过同样的写法（{@code AABB.ofSize(pos, 1, 0.3, 1)}）并<b>整段注释掉了</b>，
 * 旁边的 {@code ProjectileUtilMixin} 也是废弃状态——它的亡语杀手最终只做了渲染替换。
 * 这里改用原版的 {@link Pose#SWIMMING}（爬行）：碰撞箱由 vanilla 压成 0.6 高贴地，
 * 移动与卡位全是原版逻辑，而且因为它是<b>真实</b>碰撞箱，游戏里一切击杀手段自动作用其上，
 * 不必逐个适配刀 / 左轮 / 狙击。</p>
 *
 * <p>视线高度不跟着压低——{@code JudasEyeHeightMixin} 把 eyeHeight 拨回站立值，
 * 判定箱仍然趴在地上。爬着看世界太难操作，而"能被打中的那块"才是这套设计的关键。</p>
 *
 * <p>遁影期间：模型整个不渲染（见 {@code JudasPlayerRenderMixin}）、速度 I、{@code NO_COLLIDE} 可穿人。
 * 每 tick 用一个独立 AABB 扫接触到的玩家——注意这个判定盒与碰撞箱无关，所以【长子名分】
 * 放大它时影子的可打击大小不受影响，正合投稿"判定面积变大但受伤面积不变"。</p>
 */
public final class JudasShadow {

    /** 遁影中的犹大 → 本次已接触到的玩家。 */
    private static final Map<UUID, Set<UUID>> touched = new HashMap<>();

    /**
     * 1.13.0.5 彻底化：本次遁影是否还欠着"一点耐久"。进影（{@link #enterShadow}）记账，
     * 收尾（{@code ShadowBayonetItem#finishShadow}）扣掉并销账；死亡收尾（{@link #exitShadow}
     * 的死亡路径）只销账不扣。这样无论从哪条路收尾、收尾被触发几次，每次遁影都<b>恰好扣一次</b>
     * 耐久——修掉"刺刀不会断"（收尾时主手不是刺刀/路径漏扣）与潜在的双扣。
     */
    private static final Set<UUID> PENDING_USE = new HashSet<>();

    /** 暗影标记：玩家 UUID → 层数。 */
    private static final Map<UUID, Integer> marks = new HashMap<>();

    /** 黑烟区域：中心 + 失效时刻。 */
    private static final Map<UUID, Smoke> smokes = new HashMap<>();

    private record Smoke(double x, double y, double z, long expireAt) {
    }

    /** 暗影标记致死的死亡原因。 */
    public static final ResourceLocation SHADOW_DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(com.mozzarella.MozzarellaMod.MOD_ID, "shadow_mark");

    /** 遁影期间被我们顶掉的、原有的速度效果；退出时原样还回去。没有则为 null。 */
    private static final Map<UUID, MobEffectInstance> speedBefore = new HashMap<>();

    /**
     * 技能键开关模式下的遁影截止时刻（gameTime）。不存在 = 右键蓄力模式（由原版
     * {@code getUseDuration} 驱动倒计时）。到点由 {@link #tickShadows} 强制收尾。
     */
    private static final Map<UUID, Long> toggleEndAt = new HashMap<>();

    private JudasShadow() {
    }

    public static boolean isInShadow(UUID uuid) {
        return touched.containsKey(uuid);
    }

    public static boolean isInShadow(ServerPlayer judas) {
        return touched.containsKey(judas.getUUID());
    }

    /** 这次遁影是不是「技能键开关模式」进入的（右键蓄力模式没有 toggleEndAt 条目）。 */
    public static boolean isToggleMode(ServerPlayer judas) {
        return toggleEndAt.containsKey(judas.getUUID());
    }

    /** Bug 194：右键蓄力遁影中按技能键被吞掉的时刻（服务端），用于吞掉紧随其后的宿主附带 RELEASE。 */
    private static final Map<UUID, Long> rmbSkillPressAt = new HashMap<>();

    /**
     * Bug 194（1.12.2.24）：右键蓄力遁影的<b>服务端剩余蓄力</b>镜像。技能键按下时宿主可能
     * 直接清掉服务端的 using 状态（flag 回落 → 客户端回声放下举刀），但<b>没有</b>走 release
     * 收尾——tickShadows 用这份镜像把 using 状态与剩余时长按原节奏顶回去，flag 重新置位后
     * 客户端回声重新举刀；真实松右键（release 收尾）与蓄满（completeUsingItem）路径不受影响。
     */
    private static final Map<UUID, Integer> rmbRemaining = new HashMap<>();

    /** 右键蓄力遁影中按技能键：记下时刻（ShadowBayonetItem#toggleShadow 右键分支调用）。 */
    public static void markRmbSkillPress(ServerPlayer judas) {
        rmbSkillPressAt.put(judas.getUUID(), judas.level().getGameTime());
    }

    /**
     * Bug 194：此刻是不是"右键蓄力遁影中、刚按过技能键（≤2 tick）且手上正在蓄力刺刀"——
     * 此窗口内的 RELEASE_USE_ITEM 是宿主技能键附带的取消，服务端应吞掉；
     * 真实松开右键的时间远晚于按键，不会被误吞。
     */
    public static boolean inRmbSkillPressWindow(ServerPlayer judas) {
        if (isToggleMode(judas) || !isInShadow(judas) || !judas.isUsingItem()) {
            return false;
        }
        if (!judas.getUseItem().is(com.mozzarella.item.ModItems.SHADOW_BAYONET)) {
            return false;
        }
        Long at = rmbSkillPressAt.get(judas.getUUID());
        return at != null && judas.level().getGameTime() - at <= 2;
    }

    // ==================== 进入 / 退出 ====================

    /** 收尾时销掉"本次遁影欠的一点耐久"（扣到才算数；死亡收尾直接移除不扣）。 */
    public static boolean consumePendingUse(ServerPlayer judas) {
        return PENDING_USE.remove(judas.getUUID());
    }

    /** 遁入暗影：压成爬行形态（SWIMMING 姿势 = <b>贴地判定箱</b>，与旧版一致，Bug 168 修订：
     * 受击判定箱保持贴地 0.6 高不变）、隐形、加速、可穿人；<b>视线高度</b>由
     * JudasStandingEyeMixin 覆盖为站立眼高（只改眼睛，不动判定箱）。 */
    public static void enterShadow(ServerPlayer judas) {
        touched.put(judas.getUUID(), new HashSet<>());
        PENDING_USE.add(judas.getUUID()); // 1.13.0.5：本次遁影欠一点耐久，收尾时销账
        // 姿势要靠 JudasPoseMixin 每 tick 顶住：vanilla 的 updatePlayerPose 会不断把它算回站立，
        // 而 1.21.1 的 Player 没有 Forge 那种 setForcedPose。
        judas.setPose(Pose.SWIMMING);
        judas.refreshDimensions();
        rememberSpeedBefore(judas);
        applyShadowSpeed(judas);
        judas.addEffect(new MobEffectInstance(ModEffects.NO_COLLIDE,
                ShadowDuration(), 0, true, false, false));
        // 隐形要在别人的客户端上判定，而原版效果只同步给持有者本人，所以自己广播状态。
        broadcastState(judas, true);
        playBayonetSound(judas, com.mozzarella.ModSounds.JUDAS_CHARGE_START);
    }

    /**
     * 技能键开关模式：进入遁影，并记下按配置算出的最大持续时长（到点强制收尾）。
     * 右键模式不受影响——它由原版蓄力倒计时自动 {@code finishUsingItem}。
     *
     * <p>Bug 修复 130：技能键模式也要把服务端的 {@code usingItem} 状态顶上——客户端第一人称
     * {@code renderArmWithItem} 只认 {@code isUsingItem()}（服务端同步的 entity flag）才渲染
     * 举刀姿势，技能键不经过 {@code use()} 就没有这份状态，于是第一人称看得到遁影却看不到举刀。
     * {@code startUsingItem} 在服务端只是置状态 + 广播 flag，不触发 {@code use()} 的副作用，
     * 正好可用；剩余时长仍由 {@code toggleEndAt} 驱动（本方法的 broadcastState 会按它算 remaining，
     * 与 {@code startUsingItem} 初始化的 {@code getUseDuration} 无关）。</p>
     */
    public static void enterShadowToggle(ServerPlayer judas) {
        // Bug 修复 184 加固（服务端状态机保险丝）：任何已在遁影中的玩家（无论哪条路进来的）
        // 都不许再叠加技能键模式。一旦 toggleEndAt 被写进一场右键蓄力模式的遁影，这场遁影就会
        // 被误认成技能键模式——收尾口径（finish() 的吞 RELEASE / 169 的吞包）与到点强制收尾
        // 全部走错，右键模式就会变得「按技能键被吞、松右键也收不了尾」。正常流程里 toggleShadow
        // 已先判 !isInShadow 才进得来，这里只是把「未来任何新调用方/宿主重复分发」的可能堵死。
        if (isInShadow(judas)) {
            return;
        }
        // Bug 修复 106：必须先记 toggleEndAt 再进遁影——enterShadow 内的 broadcastState 要按
        // toggleEndAt 算 remaining，顺序反了广播出去的是 0（技能键模式没有 useItemRemainingTicks），
        // 客户端进度条首帧拿不到数据、要等第一次穿人加成才会刷新。
        toggleEndAt.put(judas.getUUID(),
                judas.serverLevel().getGameTime()
                        + (long) com.mozzarella.item.ShadowBayonetItem.maxChargeSeconds() * 20L);
        // Bug 修复 130：服务端顶上 usingItem 状态（不进 use() 副作用），让客户端第一人称举刀。
        if (judas.isUsingItem()) {
            // 理论上不可能：技能键按下时没在蓄力。保险起见先收掉旧状态。
            judas.stopUsingItem();
        }
        judas.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        // Bug 修复 157：把假举刀的倒计时拉得很长——原版 useDuration（配置最大蓄力秒数）走完会
        // 自动 completeUsingItem → releaseUsing 收尾；技能键模式的遁影不该由"假蓄力到点"结束，
        // 真实时长只由 toggleEndAt 驱动（到点走 tickShadows 强制收尾）。
        ((com.mozzarella.mixin.LivingEntityUseItemAccessor) judas).mozzarella$setUseItemRemaining(72000);
        enterShadow(judas);
    }

    /**
     * 遁影加速。<b>1.9.8.0 起改回原版的速度状态效果</b>，配置项直接填等级（0~5 = 不加速 / 速度 I~V）。
     *
     * <p>上限给到 X 是用户要的：速度每级 +20%，十级就是 3 倍速——遁影本来就是"一口气冲过去"
     * 的能力，调得动才好配。</p>
     *
     * <p>1.8.2.0 曾把它做成属性修饰符（想要百分比无级可调），但实测配置怎么改都没感觉，
     * 而静态上查不出是谁把修饰符吃了。状态效果是另一条完全不同的路，而且<b>会在效果栏里出现图标</b>——
     * 到底上没上一眼就能确认，不用再靠手感猜。</p>
     *
     * <p>两个必须注意的点：</p>
     * <ul>
     *   <li><b>关掉粒子</b>（{@code showParticles = false}）。遁影本来是隐形爬行的潜行手段，
     *       一串速度粒子飘在半空等于把人送出去。</li>
     *   <li><b>退出时要还原</b>别的来源（药水、运动员改造等）给的速度：进遁影时先把原有的那份
     *       存进 {@link #speedBefore}，出来时移除自己这份再把它放回去。
     *       当年改成属性修饰符的另一个理由就是这个，不能因为换回效果就把它丢了。</li>
     * </ul>
     *
     * <p>时长只给 3 秒、由 {@code tickShadows} 每秒续一次：这样配置改完当场生效，
     * 万一被别的东西清掉也能自己长回来，而退出后最多残留一瞬。</p>
     */
    private static void applyShadowSpeed(ServerPlayer judas) {
        int level = Math.max(0, Math.min(10, MozzarellaConfig.get().judasShadowSpeedLevel));
        if (level <= 0) {
            return;
        }
        judas.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, level - 1,
                true, false, true));
    }

    /** 进遁影前先记下他原有的速度效果（可能没有），退出时好还回去。 */
    private static void rememberSpeedBefore(ServerPlayer judas) {
        MobEffectInstance existing = judas.getEffect(MobEffects.MOVEMENT_SPEED);
        speedBefore.put(judas.getUUID(), existing == null ? null : new MobEffectInstance(existing));
    }

    private static void clearShadowSpeed(ServerPlayer judas) {
        judas.removeEffect(MobEffects.MOVEMENT_SPEED);
        MobEffectInstance restore = speedBefore.remove(judas.getUUID());
        if (restore != null) {
            judas.addEffect(restore);
        }
    }

    /**
     * 刺刀三个事件音的统一出口。定点播放（单声道，所以有方位），音量走配置——
     * 这三声等于把遁影的起止暴露给附近的人，是这套潜行能力的对策面，音量直接影响强度。
     */
    private static void playBayonetSound(net.minecraft.world.entity.Entity at,
            net.minecraft.sounds.SoundEvent sound) {
        float volume = Math.max(0, MozzarellaConfig.get().judasBayonetSoundVolume) / 100.0F;
        if (volume <= 0f || !(at.level() instanceof ServerLevel level)) {
            return;
        }
        level.playSound(null, at.getX(), at.getEyeY(), at.getZ(), sound,
                net.minecraft.sounds.SoundSource.PLAYERS, volume, 1.0F);
    }

    /**
     * 1.13.0.5：遁影收尾时自动打开半径内<b>未爆的列车门</b>（{@code SmallDoor}，两格高，
     * 方块实体在下半格）。与宿主撬棍同款的门判定：块实体在点击处或其下一格；只开不炸。
     *
     * <p>1.13.0.6：只开<b>没有上锁</b>的普通门——宿主 {@code SmallDoorBlock#canOpenDoor} 里
     * 空手能开的门要求 {@code keyName} 为空（工程锁 LockItem、钥匙门等都会给门写
     * {@code keyName}，如 {@code locked:xxx}）；有 keyName 的门空手点会提示「需要钥匙」，
     * 遁影收尾也不该替犹大免费撬开，故跳过。</p>
     *
     * <p>1.13.0.7：列车门分普通门与<b>钢门</b>——钢门（{@code TrainDoorBlock} 系：
     * TrainDoorBlock / PlaneTrainDoorBlock / UpTrainDoorBlock）<b>放置即锁</b>，
     * 即使 {@code keyName} 为空、空手也打不开（宿主走 {@code useWithoutItemGeneric}：
     * 需要铁门钥匙 / 开锁器 / 事件放行，否则 FAIL「tip.door.locked」）。遁影收尾也不开钢门。
     * 三种钢门变体继承自不同的普通门基类，不能用 {@code instanceof TrainDoorBlock} 一网打尽，
     * 所以显式列全三类（以及未来可能的 TrainDoor 命名变体，用类名后缀兜底）。</p>
     */
    private static void openNearbyTrainDoors(ServerPlayer judas, ServerLevel level, int radius) {
        net.minecraft.core.BlockPos center = judas.blockPosition();
        net.minecraft.core.BlockPos from = center.offset(-radius, -radius, -radius);
        net.minecraft.core.BlockPos to = center.offset(radius, radius, radius);
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(from, to)) {
            net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof io.wifi.starrailexpress.content.block_entity.SmallDoorBlockEntity door)
                    || door.isBlasted()) {
                continue;
            }
            // 1.13.0.6：上锁的门（keyName 非空 = 需要钥匙/开锁器/撬棍流程）不自动开，
            // 与宿主"空手点门"的可开判定对齐（有锁的门空手开不了）。
            if (!door.getKeyName().isEmpty()) {
                continue;
            }
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            net.minecraft.world.level.block.Block b = state.getBlock();
            if (!(b instanceof io.wifi.starrailexpress.content.block.SmallDoorBlock block)
                    || block.isOpen(state)) {
                continue;
            }
            // 1.13.0.7：钢门（TrainDoor 系 = 放置即锁，空手也打不开）不自动开——
            // 即使 keyName 为空。显式列全部已知变体 + 类名兜底（未来的 TrainDoor 变体）。
            if (b instanceof io.wifi.starrailexpress.content.block.TrainDoorBlock
                    || b instanceof io.wifi.starrailexpress.content.block.PlaneTrainDoorBlock
                    || b instanceof io.wifi.starrailexpress.content.block.UpTrainDoorBlock
                    || b.getClass().getName().endsWith("TrainDoorBlock")) {
                continue;
            }
            block.open(state, level, door, pos.immutable());
        }
    }

    /** 结束遁影：恢复站姿、结算失明与标记。 */
    public static void exitShadow(ServerPlayer judas) {
        toggleEndAt.remove(judas.getUUID());
        rmbSkillPressAt.remove(judas.getUUID());
        rmbRemaining.remove(judas.getUUID());
        PENDING_USE.remove(judas.getUUID()); // 1.13.0.5：销账（正常收尾在 finishShadow 已先扣并移除）
        Set<UUID> victims = touched.remove(judas.getUUID());
        // Bug 修复 130：技能键模式的服务端 usingItem 状态由 enterShadowToggle 顶上，
        // 收尾时必须清掉——否则 useItemRemaining 减到 0 会再走一次 completeUsingItem →
        // finishShadow 二次收尾（重复冷却/耐久）。stopUsingItem 只清状态与 flag，不再回调
        // releaseUsing，右键模式此时已松手/蓄满，重复调用也幂等。
        if (judas.isUsingItem()) {
            judas.stopUsingItem();
        }
        judas.setPose(Pose.STANDING);
        judas.refreshDimensions();
        clearShadowSpeed(judas);
        // 1.13.0.5：无碰撞效果按配置决定"立即消失"还是"再留 X 秒"（遁影收尾的穿人余威）。
        // 只对仍存活生效；死亡收尾不保留（死人没有碰撞意义）。
        if (judas.level() instanceof ServerLevel level && GameUtils.isPlayerAliveAndSurvival(judas)) {
            MozzarellaConfig cfg = MozzarellaConfig.get();
            if (cfg.judasShadowNoCollideLinger && cfg.judasShadowNoCollideLingerSeconds > 0) {
                judas.addEffect(new MobEffectInstance(ModEffects.NO_COLLIDE,
                        cfg.judasShadowNoCollideLingerSeconds * 20, 0, true, false, false));
            } else {
                judas.removeEffect(ModEffects.NO_COLLIDE);
            }
            // 1.13.0.5：收尾瞬间自动打开半径内未爆的列车门（逃跑/进场用），开完的不管。
            if (cfg.judasShadowOpenDoors && cfg.judasShadowOpenDoorRadius > 0) {
                openNearbyTrainDoors(judas, level, cfg.judasShadowOpenDoorRadius);
            }
        } else {
            judas.removeEffect(ModEffects.NO_COLLIDE);
        }
        broadcastState(judas, false);
        playBayonetSound(judas, com.mozzarella.ModSounds.JUDAS_CHARGE_END);

        if (victims == null || !(judas.level() instanceof ServerLevel level)) {
            return;
        }
        // 失明时长：默认还是投稿原文的"接触人数 + 1 秒"，两段都可配——把"每人追加"调成 0
        // 就变成固定时长，把基础值调成 0 就是纯按人数算。
        int blindTicks = blindSeconds(victims.size()) * 20;
        for (UUID id : victims) {
            ServerPlayer victim = level.getServer().getPlayerList().getPlayer(id);
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue;
            }
            victim.removeEffect(ModEffects.MOVE_BANED);
            victim.removeEffect(ModEffects.TURN_BANED);
            victim.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (blindTicks > 0) {
                applyBlind(victim, blindTicks);
            }
            addMark(judas, victim);
        }

        if (hasBirthright(judas)) {
            releaseSmoke(judas, level);
        }
    }

    /**
     * Bug 修复 114：蓄力结束时糊在被穿过者脸上的"看不见"效果——失明与黑暗<b>两个独立开关</b>，
     * 可同时开启（都开则两个效果都加）。默认只开黑暗（1.9.17.0 起：失明是一层硬糊的黑雾还会禁疾跑；
     * 黑暗是一阵一阵压下来、看得见轮廓，被穿过的人跑得掉）。
     */
    private static void applyBlind(ServerPlayer victim, int ticks) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (cfg.judasBlindEnabled) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, true, false, true));
        }
        if (cfg.judasDarknessEnabled) {
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks, 0, true, false, true));
        }
    }

    /** 蓄力结束时被穿过的人看不见几秒。默认 = 人数 + 1，与投稿原文一致。 */
    public static int blindSeconds(int victimCount) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        return Math.max(0, cfg.judasBlindBaseSeconds)
                + Math.max(0, cfg.judasBlindPerVictimSeconds) * Math.max(0, victimCount);
    }

    private static int ShadowDuration() {
        // 略长于最长蓄力，退出时会主动移除，不依赖它自然到期。
        return (com.mozzarella.item.ShadowBayonetItem.maxChargeSeconds() + 1) * 20;
    }

    // ==================== 每 tick ====================

    public static void serverTick(MinecraftServer server) {
        tickShadows(server);
        tickSmokes(server);
    }

    private static void tickShadows(MinecraftServer server) {
        if (touched.isEmpty()) {
            return;
        }
        // 蓄力途中倒下的犹大：releaseUsing 再也不会来了，得在这里替他收尾，
        // 否则加速修饰符会一直挂在他身上。技能键模式到点强制收尾的也在这里汇合。
        // 收集完再处理，别在遍历里改 map。
        List<ServerPlayer> deadInShadow = null;
        List<ServerPlayer> forceFinish = null;
        for (Map.Entry<UUID, Set<UUID>> e : touched.entrySet()) {
            ServerPlayer judas = server.getPlayerList().getPlayer(e.getKey());
            if (judas == null || !(judas.level() instanceof ServerLevel level)) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(judas)) {
                if (deadInShadow == null) {
                    deadInShadow = new ArrayList<>();
                }
                deadInShadow.add(judas);
                continue;
            }
            // 技能键开关模式：最大持续时长到点 → 强制收尾（退出 + 冷却 + 耐久）
            Long endAt = toggleEndAt.get(judas.getUUID());
            if (endAt != null && level.getGameTime() >= endAt) {
                if (forceFinish == null) {
                    forceFinish = new ArrayList<>();
                }
                forceFinish.add(judas);
                continue;
            }
            // Bug 修复 157：技能键模式不依赖"按住右键"——客户端没按住会立刻发 RELEASE 包，
            // 服务端一旦把 using 状态清掉，第一人称举刀就没了（并可能顺带走 releaseUsing 收尾）。
            // 每 tick 把假举刀顶回去（倒计时拉长，收尾只认 toggleEndAt / 技能键 / 死亡）。
            if (endAt != null && judas.getMainHandItem().is(com.mozzarella.item.ModItems.SHADOW_BAYONET)
                    && !judas.isUsingItem()) {
                judas.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                ((com.mozzarella.mixin.LivingEntityUseItemAccessor) judas)
                        .mozzarella$setUseItemRemaining(72000);
            }
            // Bug 194（1.12.2.24）：右键蓄力模式的 using 状态同样可能被宿主技能键附带调用清掉
            // （flag 回落 → 客户端回声放下举刀，但未走 release 收尾）。用 rmbRemaining 按原节奏
            // 顶回去：仍在使用的 tick 记录实际剩余；被清掉的 tick 用「上次剩余 − 1」重新 startUsingItem
            // 并盖回剩余——蓄力倒计时不因被清而延长，到 0 照常 completeUsingItem 收尾。
            // 1.13.0.5 修订：顶回只在「宿主技能键按下 ≤2 tick 的窗口」内做（那次清除是宿主附带的）；
            // 窗口外 using 被清 = 真实松手但 release 包丢了/被客户端吞（偶发收不了尾、
            // 得再按一次右键才结束的根因）——不再续，直接收尾。
            if (endAt == null && judas.getMainHandItem().is(com.mozzarella.item.ModItems.SHADOW_BAYONET)) {
                if (judas.isUsingItem()) {
                    rmbRemaining.put(judas.getUUID(), judas.getUseItemRemainingTicks());
                } else if (inRmbSkillPressWindow(judas)) {
                    Integer last = rmbRemaining.get(judas.getUUID());
                    int resume = (last == null ? 0 : last) - 1;
                    if (resume <= 0) {
                        resume = 1;
                    }
                    com.mozzarella.MozzarellaMod.LOGGER.debug(
                            "[Bug194X-S] 右键遁影 using 状态被外清(技能键窗口内)，顶回剩余 {} tick（UUID={}）",
                            resume, judas.getUUID());
                    judas.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                    ((com.mozzarella.mixin.LivingEntityUseItemAccessor) judas)
                            .mozzarella$setUseItemRemaining(resume);
                    rmbRemaining.put(judas.getUUID(), resume);
                } else {
                    // 窗口外 using 被清：收尾由 release 负责但没到（松手丢包/被吞），
                    // 这里兜底结束，避免"再按一次右键才结束"的卡死。
                    com.mozzarella.MozzarellaMod.LOGGER.debug(
                            "[Bug194X-S] 右键遁影 using 被清且不在技能键窗口 → 直接收尾（UUID={}）",
                            judas.getUUID());
                    rmbRemaining.remove(judas.getUUID());
                    if (forceFinish == null) {
                        forceFinish = new ArrayList<>();
                    }
                    forceFinish.add(judas);
                    continue;
                }
            }
            // 加速每秒续一次：配置改完当场生效，被别的东西清掉也能自己长回来。
            if (server.getTickCount() % 20 == 0) {
                applyShadowSpeed(judas);
            }
            // 接触判定盒：与碰撞箱无关，所以放大它不会让影子更好打。
            double reach = MozzarellaConfig.get().judasTouchRadius / 10.0;
            if (hasBirthright(judas)) {
                reach += MozzarellaConfig.get().judasBirthrightTouchBonus / 10.0;
            }
            AABB box = judas.getBoundingBox().inflate(reach);
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
            for (ServerPlayer other : level.players()) {
                if (other.getUUID().equals(judas.getUUID())
                        || !GameUtils.isPlayerAliveAndSurvival(other)
                        || !other.getBoundingBox().intersects(box)) {
                    continue;
                }
                // 自己人不标记：杀手阵营与杀手方中立都跳过。
                if (SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(other))) {
                    continue;
                }
                freeze(other);
                // Set#add 只在第一次穿过这个人时返回 true，正好是"每标记到人触发一次"。
                // 在被标记者身上播，而不是犹大身上——他人在影子里，声音从受害者那边响起才对得上画面。
                if (e.getValue().add(other.getUUID())) {
                    playBayonetSound(other, com.mozzarella.ModSounds.JUDAS_MARK);
                    extendCharge(judas);
                }
            }
            // 已经被穿过的人：每 tick 把定身续上。遁影时长会被"每穿过一人 +0.5 秒"顶长，
            // 定身若还按最初那个固定时长算，人就会在遁影结束前提前活动开。
            for (UUID id : e.getValue()) {
                ServerPlayer held = server.getPlayerList().getPlayer(id);
                if (held != null && GameUtils.isPlayerAliveAndSurvival(held)) {
                    holdFrozen(held);
                }
            }
        }
        if (deadInShadow != null) {
            for (ServerPlayer judas : deadInShadow) {
                exitShadow(judas);
            }
        }
        if (forceFinish != null) {
            for (ServerPlayer judas : forceFinish) {
                com.mozzarella.item.ShadowBayonetItem.finishShadow(judas);
            }
        }
    }

    /**
     * 每穿过一个<b>没穿过过的</b>人，这次遁影的最大持续时间就往后顶一点。
     *
     * <p>原版只在 {@code startUsingItem} 那一刻用 {@code getUseDuration} 定下倒计时，
     * 之后逐 tick 自减，所以只能直接把 {@code useItemRemaining} 加回去
     *（见 {@link com.mozzarella.mixin.LivingEntityUseItemAccessor}）。
     * 只加服务端这一份就够——什么时候算蓄满是服务端说了算。</p>
     */
    private static void extendCharge(ServerPlayer judas) {
        int bonus = Math.max(0, MozzarellaConfig.get().judasBayonetChargeBonusTicks);
        if (bonus <= 0) {
            return;
        }
        // 技能键开关模式：没有 useItemRemaining 可加，直接顶截止时刻。
        Long endAt = toggleEndAt.get(judas.getUUID());
        if (endAt != null) {
            toggleEndAt.put(judas.getUUID(), endAt + bonus);
            // Bug 修复 72：穿人加成顶长了时长，进度条必须跟着更新（客户端等广播）。
            broadcastState(judas, true);
            return;
        }
        if (!judas.isUsingItem()
                || !(judas.getUseItem().getItem() instanceof com.mozzarella.item.ShadowBayonetItem)) {
            return;
        }
        ((com.mozzarella.mixin.LivingEntityUseItemAccessor) judas)
                .mozzarella$setUseItemRemaining(judas.getUseItemRemainingTicks() + bonus);
        // 右键蓄力模式同理：加成后原版蓄力条会自己涨，我们的进度条也等这份广播。
        broadcastState(judas, true);
    }

    /** 续一次定身（只刷时长，不再动速度，免得每 tick 往客户端推一次位移包）。 */
    private static void holdFrozen(ServerPlayer victim) {
        int hold = 20;
        victim.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, hold, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(ModEffects.TURN_BANED, hold, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold, 9, false, false, false));
    }

    /**
     * 定住被影子穿过的人，直到蓄力结束（{@link #exitShadow} 里解除）。
     *
     * <p>宿主的 {@code MOVE_BANED} / {@code TURN_BANED} 只是在<b>客户端</b>屏蔽按键
     * （{@code MobEffectKeyMixin} 拦 {@code KeyMapping}），而且它自己先判了大厅与创造模式就直接放行——
     * 只靠它，人照样能走。所以再叠一层纯服务端的硬定身：缓慢 X 把移动速度属性直接压到 0
     * （每级 -15%，10 级 = -150%，属性下限截到 0），这层是走属性同步的，客户端算移动时也认。
     * 顺手清掉水平速度并置 {@code hurtMarked}，把冲刺、跳跃带来的惯性也一并掐断。</p>
     */
    private static void freeze(ServerPlayer victim) {
        // 时长要盖住整段蓄力：人一旦离开接触盒就不再续期，得撑到 exitShadow 主动解除为止。
        int hold = (com.mozzarella.item.ShadowBayonetItem.maxChargeSeconds() + 2) * 20;
        victim.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, hold, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(ModEffects.TURN_BANED, hold, 0, false, false, true));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold, 9, false, false, false));
        // y 只截正数：下落照旧，别让人卡在半空。
        Vec3 motion = victim.getDeltaMovement();
        victim.setDeltaMovement(0, Math.min(0, motion.y), 0);
        victim.hurtMarked = true;
    }

    private static void tickSmokes(MinecraftServer server) {
        if (smokes.isEmpty()) {
            return;
        }
        double radius = MozzarellaConfig.get().judasSmokeRadius;
        smokes.entrySet().removeIf(entry -> {
            Smoke s = entry.getValue();
            ServerLevel level = server.overworld();
            if (level.getGameTime() >= s.expireAt()) {
                return true;
            }
            AABB area = new AABB(s.x() - radius, s.y() - radius, s.z() - radius,
                    s.x() + radius, s.y() + radius, s.z() + radius);
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
            for (ServerPlayer p : level.players()) {
                if (!GameUtils.isPlayerAliveAndSurvival(p) || !p.getBoundingBox().intersects(area)) {
                    continue;
                }
                // 自己人不减速，与暗影标记同一条线：黑烟是犹大自己脚下留的，蓄力一结束他就站在
                // 烟心里；杀手阵营与杀手方中立也一并放行，免得自家人被自家烟粘住。
                if (p.getUUID().equals(entry.getKey())
                        || SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(p))) {
                    continue;
                }
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false, true));
            }
            return false;
        });
    }

    /**
     * 【长子名分】：蓄力结束时在原地留一团黑烟。
     *
     * <p>视觉直接借宿主烟雾弹那套（{@code CreateClientSmokeAreaPacket}，客户端
     * {@code ClientSmokeAreaManager} 会渲染），但<b>不</b>走 {@code ServerSmokeAreaManager}——
     * 它的 tick 自带失明效果，而设计要的是缓慢 I，所以减速判定仍由我们自己每 tick 做。</p>
     */
    private static void releaseSmoke(ServerPlayer judas, ServerLevel level) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int duration = cfg.judasSmokeSeconds * 20;
        smokes.put(judas.getUUID(), new Smoke(judas.getX(), judas.getY(), judas.getZ(),
                level.getGameTime() + duration));

        Vec3 center = judas.position();
        CreateClientSmokeAreaPacket packet =
                new CreateClientSmokeAreaPacket(center, cfg.judasSmokeRadius, duration);
        for (ServerPlayer p : level.players()) {
            ServerPlayNetworking.send(p, packet);
        }
    }

    // ==================== 暗影标记 ====================

    /**
     * 给目标加一层标记。攒够层数即死；若目标有盾，则改为消耗这些层数击碎护盾。
     *
     * <p>致死门槛在持有【长子名分】时从 3 层降到 2 层。投稿注明"先前已经拥有 2 层标记的玩家不受
     * 影响"，所以只在<b>本次加满</b>时判定，不追溯已经躺在 2 层上的人。</p>
     */
    private static void addMark(ServerPlayer judas, ServerPlayer victim) {
        int before = marks.getOrDefault(victim.getUUID(), 0);
        int now = before + 1;
        int threshold = hasBirthright(judas)
                ? MozzarellaConfig.get().judasBirthrightMarksToKill
                : MozzarellaConfig.get().judasMarksToKill;

        // 门槛降低不追溯：本次之前就已达标的，这一刀才让他跨过去。
        if (now < threshold) {
            marks.put(victim.getUUID(), now);
            syncMarks(judas, victim.getUUID(), now);
            victim.displayClientMessage(Component.translatable(
                    "message.mozzarella.judas.marked", now, threshold), true);
            return;
        }

        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(victim);
        if (armor.hasArmor()) {
            // 有盾：消耗满层破盾，人不死。
            //
            // 走 consumeArmor() 而不是自己减 armor 字段：SRE 4.3.6 起限时护盾是独立的一池，
            // 这个方法会<b>先扣限时、再扣常驻</b>（与宿主自己扣盾的口径一致）；
            // hasArmor() 同样是按两池之和判定的。它内部不 sync，所以补一句。
            armor.consumeArmor();
            armor.sync();
            marks.put(victim.getUUID(), 0);
            syncMarks(judas, victim.getUUID(), 0);
            victim.displayClientMessage(
                    Component.translatable("message.mozzarella.judas.shield_broken"), true);
            judas.displayClientMessage(
                    Component.translatable("message.mozzarella.judas.broke_shield", victim.getDisplayName()), true);
            return;
        }
        marks.remove(victim.getUUID());
        syncMarks(judas, victim.getUUID(), 0);
        GameUtils.killPlayer(victim, true, judas, SHADOW_DEATH_REASON);
    }

    /**
     * 把某人的标记层数同步给<b>所有</b>堕化犹大。
     *
     * <p>发给所有犹大而不只是下手那个：层数是全局的，同局若有多个犹大，谁都该看到同一份情报。
     * 标记层数只对犹大可见，所以不广播给其他人。</p>
     */
    private static void syncMarks(ServerPlayer judas, UUID target, int count) {
        if (!(judas.level() instanceof ServerLevel level)) {
            return;
        }
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
        JudasMarkSyncPayload payload = new JudasMarkSyncPayload(target, count);
        for (ServerPlayer p : level.players()) {
            if (isJudasRole(gw.getRole(p))) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    public static int markCount(UUID uuid) {
        return marks.getOrDefault(uuid, 0);
    }

    /**
     * 被标记者<b>被别的杀手</b>做掉时，全场堕化犹大分赃。
     *
     * <p>投稿的意思是"标记替队友创造了战果"，所以：犹大自己下的手不算——他用刺刀致死时
     * 层数已在 {@link #addMark} 里清零、这里也读不到；用别的手段亲手杀掉更明显是自己的功劳。
     * 同局多个犹大时全部发放，理由和 {@link #syncMarks} 一样：标记是共享情报。</p>
     *
     * <p>顺带把死者的标记清干净并同步，否则下一个人复用不到、犹大的透视里还挂着幽灵层数。</p>
     */
    public static void onPlayerDeath(net.minecraft.world.entity.player.Player victim,
                                     net.minecraft.world.entity.player.Player killer,
                                     ResourceLocation reason) {
        int count = marks.getOrDefault(victim.getUUID(), 0);
        if (count <= 0 || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        marks.remove(victim.getUUID());

        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
        JudasMarkSyncPayload clear = new JudasMarkSyncPayload(victim.getUUID(), 0);
        boolean payout = (MozzarellaConfig.get().pigBoConvertedDeathRewards
                || !PigBoConversion.isConverted(victim))
                && MozzarellaConfig.get().judasAllyKillCoin > 0
                && killer instanceof ServerPlayer killerPlayer
                && !killer.getUUID().equals(victim.getUUID())
                && SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(killerPlayer))
                && !isJudasRole(gw.getRole(killerPlayer));

        for (ServerPlayer p : level.players()) {
            if (!isJudasRole(gw.getRole(p))) {
                continue;
            }
            ServerPlayNetworking.send(p, clear);
            if (payout && GameUtils.isPlayerAliveAndSurvival(p)) {
                io.wifi.starrailexpress.cca.SREPlayerShopComponent shop =
                        io.wifi.starrailexpress.cca.SREPlayerShopComponent.KEY.get(p);
                shop.addToBalance(MozzarellaConfig.get().judasAllyKillCoin);
                shop.sync();
                p.displayClientMessage(Component.translatable("message.mozzarella.judas.ally_kill_bounty",
                        victim.getDisplayName(), MozzarellaConfig.get().judasAllyKillCoin), true);
            }
        }
    }

    // ==================== 工具 ====================

    /** 背包里是否有【长子名分】。 */
    private static boolean hasBirthright(ServerPlayer judas) {
        for (int i = 0; i < judas.getInventory().getContainerSize(); i++) {
            if (judas.getInventory().getItem(i).is(ModItems.BIRTHRIGHT)) {
                return true;
            }
        }
        return false;
    }

    private static void broadcastState(ServerPlayer judas, boolean active) {
        if (!(judas.level() instanceof ServerLevel level)) {
            return;
        }
        int remaining;
        int maxTicks;
        if (active) {
            // 技能键开关模式：到点强制收尾的是 toggleEndAt，剩余直接按它算。
            // 右键蓄力模式：剩余看原版 useItemRemainingTicks（蓄满/松手由原版驱动收尾）。
            Long endAt = toggleEndAt.get(judas.getUUID());
            if (endAt != null) {
                remaining = (int) Math.max(0, endAt - level.getGameTime());
                maxTicks = com.mozzarella.item.ShadowBayonetItem.maxChargeSeconds() * 20;
            } else {
                remaining = judas.isUsingItem() ? judas.getUseItemRemainingTicks() : 0;
                maxTicks = com.mozzarella.item.ShadowBayonetItem.maxChargeSeconds() * 20;
            }
        } else {
            remaining = 0;
            maxTicks = 0;
        }
        JudasShadowStatePayload payload = new JudasShadowStatePayload(judas.getUUID(), active,
                hasBirthright(judas), remaining, maxTicks);
        for (ServerPlayer p : level.players()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    /** 开局清理跨局残留。 */
    public static void reset(ServerLevel level) {
        touched.clear();
        marks.clear();
        smokes.clear();
        toggleEndAt.clear();
        rmbSkillPressAt.clear();
        rmbRemaining.clear();
        // 上一局若有人是在遁影中间下线/结算的，加速还挂着，开局摘干净。
        // 只动"确实进过遁影"的那几个人——clearShadowSpeed 现在会 removeEffect(MOVEMENT_SPEED)，
        // 对全场无差别调用会把别人正常喝到的速度也一并清掉。
        if (level != null && level.getServer() != null) {
            for (UUID id : new ArrayList<>(speedBefore.keySet())) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p != null) {
                    clearShadowSpeed(p);
                } else {
                    speedBefore.remove(id);
                }
            }
        }
        speedBefore.clear();
    }

    private static boolean isJudasRole(io.wifi.starrailexpress.api.SRERole role) {
        return role != null && role.identifier().equals(JudasRole.ID);
    }
}
