package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.InstinctImmunityPayload;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SRERoleWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.Nullable;

/**
 * 远野汉娜的主动技能【飘浮】。
 *
 * <h3>机制（1.14.0.0 定稿）</h3>
 * <ul>
 *   <li><b>开关式</b>：按一次技能键（或手持扫帚/魔法扫帚右键，第 66 项）开启，再按一次关闭；
 *       关闭的路子有四条：自己关、体力耗尽被强制中断、死亡/掉线/职业变化、对局结束。</li>
 *   <li><b>冷却只由"体力耗尽"触发</b>（第 67 项）：开启与手动关闭都<b>不</b>进冷却，
 *       技能栏一直显示"就绪"；只有体力见底被强制中断时才上 {@code tonoHannaFloatCooldownSeconds}
 *       秒冷却（那一刻同时把扫帚/魔法扫帚两件物品一起上冷却，第 66 项）。</li>
 *   <li><b>飘浮 = 关掉自己的重力</b>：{@code setNoGravity(true)} 是会同步给客户端的实体数据，
 *       所以客户端本地那位也不再掉——两侧一致，不需要任何客户端模组或每刻的位置包。</li>
 *   <li><b>最高离地 0.5 格</b>：开启瞬间如果站在地面上，直接抬到地面之上 {@value #ASCEND_LIMIT} 格；
 *       腾空后既不下坠也不能上升（{@code capY} 由服务端每刻兜底：一旦有人用跳跃/台阶把自己顶上去，
 *       立刻拉回来）。抬到半格也有个副作用：{@code onGround} 变 false，原版跳跃要求站在地面，
 *       于是"跳跃上升"这条路天然被堵住。</li>
 *   <li><b>水平移动照常</b>：腾空状态下原版用的是"飞行速度"那档加速度，
 *       所以平移手感接近创造飞行，只是高度锁死。</li>
 *   <li><b>体力倍率</b>（消耗，越大越费）：空手 ×{@value #MULT_NO_BROOM}、
 *       手持（主手或副手）扫帚 ×{@value #MULT_BROOM}、魔法扫帚 ×{@value #MULT_MAGIC_BROOM}。
 *       宿主那条体力逻辑"不疾跑就每刻回 0.4"仍在跑，所以这里把回速一起补偿掉，
 *       实际净消耗就是上面的倍率本身（见 {@link #staminaDrainPerTick}）。</li>
 *   <li><b>体力同时<u>同步给本人客户端</u></b>（第 62 项）：宿主的体力值是<b>客户端本地</b>算的
 *       （{@code StaminaS2CPacket} 只有调试指令会发），所以服务端这边怎么扣，玩家那条体力条都看不见——
 *       表现为"飘浮期间体力条还是满的，突然就被强制中断"。现在飘浮期间每刻把服务端的真实值
 *       单发给本人，体力条与真实消耗一致。</li>
 *   <li><b>直觉隐形</b>：飘浮期间对局内活人的直觉（杀手透视）不可见——复用亡命凑so【隐匿行踪】
 *       那条广播链路（{@code InstinctImmunityPayload} + 客户端 {@code InstinctImmunityClientState}），
 *       每秒续一次、关闭时撤销；旁观/死亡的观战者与创造模式照旧能看见她。</li>
 *   <li><b>魔法扫帚连带</b>（第 68 项）：开启飘浮的<b>那一刻</b>，把当时 2 格内最近的一名玩家一起抬起来
 *       （同样关重力、同样不能上升），之后不再持续跟踪（对方走远也不脱钩）；汉娜的飘浮结束时一起释放，
 *       对方死亡/掉线也会放开。</li>
 * </ul>
 *
 * <p>所有状态只活在服务端内存里（一局一清）：{@link #ACTIVE} / {@link #ESCAPED}，
 * 对局开始与结束时由 {@code MozzarellaMod} 调 {@link #reset()}。</p>
 */
public final class TonoHannaFloat {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "tono_hanna_float");

    /** 开启瞬间离地高度上限（格）：站在地面上 → 抬这么高；在空中 → 原地不动。 */
    public static final double ASCEND_LIMIT = 0.5;

    /** 体力消耗倍率的<b>默认值</b>（实际读配置里的百分比，见 {@code MozzarellaConfig.tonoHannaDrainPct*}）。 */
    public static final double MULT_NO_BROOM = 1.5;
    public static final double MULT_BROOM = 1.25;
    public static final double MULT_MAGIC_BROOM = 0.75;

    /** 直觉免疫的续期间隔 / 每次授予时长（刻）：每 20 刻续 40 刻，留一点网络抖动余量。 */
    private static final int IMMUNITY_REFRESH_TICKS = 20;
    private static final int IMMUNITY_GRANT_TICKS = 40;

    /**
     * 高度保持的容差（格）：脚部偏离目标高度超过这个值就拉回去（第 76 项）。
     *
     * <p>只有"开启瞬间客户端还没收到 noGravity"那几刻、以及被击退/跳起来时才会触发，
     * 稳定悬停后不会再发位置包。</p>
     */
    private static final double HOLD_TOLERANCE = 0.15;

    /** 飘浮中的玩家 → 状态。 */
    private static final Map<UUID, State> ACTIVE = new HashMap<>();

    /** 体力耗尽而被强制退出的玩家 → 该在哪个游戏刻之前不允许再开（兜底，宿主冷却之外的保险）。 */
    private static final Map<UUID, Long> ESCAPED = new HashMap<>();

    private static SRERole role;

    /** 飘浮状态。 */
    private static final class State {
        /** 悬停的目标脚部 Y（第 76 项：开启时定死，之后一直保持在这个高度）。 */
        double hoverY;
        /** 被魔法扫帚连带抬起来的玩家（可空）。 */
        @Nullable
        UUID escort;
        /** 被抬起那位的目标 Y。 */
        double escortCapY;
        /** 上次续直觉免疫的游戏刻。 */
        long lastImmunityTick;
    }

    private TonoHannaFloat() {
    }

    // ==================== 注册 ====================

    public static void register(SRERole hannaRole) {
        role = hannaRole;
        // 第 67 项：技能本体不给"释放即冷却"——冷却只在体力耗尽时由 stop() 手动上（10 秒），
        // 所以这里 cooldownTicks = 0，且不再是 toggleable（冷却期间按下去就该被宿主挡下并提示）。
        RoleSkill.register(hannaRole,
                RoleSkill.skill(SKILL_ID, "skill.mozzarella.tono_hanna.float", TonoHannaFloat::onSkill)
                        .cooldownTicks(0)
                        .showOnHud(true)
                        .noAnnouncement()   // 提示语自己发（开/关/没体力/体力耗尽各不相同）
                        .build());

        // 第 66 项：手持扫帚或魔法扫帚右键 = 按技能键（开关【飘浮】）。
        // 物品本身没有右键功能，所以这里接管得干净；两者与技能一起冷却——
        // 体力耗尽那次会把两件物品也一起上冷却（见 stop()），冷却中右键不再生效。
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel)) {
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            }
            if (!stack.is(ModItems.BROOM) && !stack.is(ModItems.MAGIC_BROOM)) {
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            }
            if (!TonoHannaRole.isTonoHanna(sp)) {
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            }
            if (sp.getCooldowns().isOnCooldown(stack.getItem())) {
                return net.minecraft.world.InteractionResultHolder.fail(stack);
            }
            boolean used = RoleSkill.beginUse(sp, null, 0, RoleSkill.Phase.PRESS);
            return used
                    ? net.minecraft.world.InteractionResultHolder.success(stack)
                    : net.minecraft.world.InteractionResultHolder.fail(stack);
        });
    }

    // ==================== 技能入口 ====================

    private static boolean onSkill(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer player = ctx.player();
        if (ACTIVE.containsKey(player.getUUID())) {
            stop(player, StopCause.MANUAL);
            return true;
        }
        // 冷却中（宿主不让用）就别提示"体力不足"了，交给宿主自己的冷却提示。
        if (!ctx.skillReady()) {
            ctx.abilityCCA().showUnavailableMessage(SKILL_ID);
            return false;
        }
        return start(player);
    }

    /** 开启【飘浮】。 */
    public static boolean start(ServerPlayer player) {
        if (role == null || !GameUtils.isPlayerAliveAndSurvival(player)) {
            return false;
        }
        if (!TonoHannaRole.isTonoHanna(player)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) {
            return false;
        }
        Long until = ESCAPED.get(player.getUUID());
        if (until != null && until > player.level().getGameTime()) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.tono_hanna.no_stamina"), true);
            return false;
        }
        ESCAPED.remove(player.getUUID());

        // 体力还没被宿主初始化过（哨兵 -1）时先填满，否则第一刻就会判定"体力耗尽"。
        float stamina = staminaOf(player);
        float cap = maxStamina(player);
        if (stamina <= -0.99f) {
            stamina = cap;
        }
        if (stamina <= 0.05f) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.tono_hanna.no_stamina"), true);
            return false;
        }
        setStamina(player, stamina);
        syncStamina(player, stamina);

        State state = new State();
        ServerLevel level = player.serverLevel();
        double y = player.getY();
        // 站在地面上 → 抬到离地 0.5 格（爬升上限也就是这一抬）；在空中 → 原地悬住，不能再升。
        if (player.onGround()) {
            y += ASCEND_LIMIT;
            player.teleportTo(level, player.getX(), y, player.getZ(), player.getYRot(), player.getXRot());
        }
        // 第 76 项：记下这个高度并一直保持（不再只是"上限"，也不再让它慢慢掉回地面）
        state.hoverY = y;
        state.lastImmunityTick = level.getGameTime();

        player.setNoGravity(true);
        player.fallDistance = 0.0f;
        ACTIVE.put(player.getUUID(), state);

        // 第 68 项：连带抬人在"开启的这一刻"抓取一次，之后不再跟踪。
        attachEscortIfAny(player, state);

        if (MozzarellaConfig.get().tonoHannaInstinctImmunityWhileFloating) {
            broadcastImmunity(player, IMMUNITY_GRANT_TICKS);
        }
        player.displayClientMessage(
                Component.translatable("message.mozzarella.tono_hanna.float_on"), true);
        level.playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP,
                SoundSource.PLAYERS, 0.7f, 1.4f);
        return true;
    }

    /** 退出【飘浮】。 */
    private static void stop(ServerPlayer player, StopCause cause) {
        State state = ACTIVE.remove(player.getUUID());
        if (state == null) {
            return;
        }
        releaseEscort(player, state, true);
        player.setNoGravity(false);
        player.fallDistance = 0.0f;
        if (MozzarellaConfig.get().tonoHannaInstinctImmunityWhileFloating) {
            broadcastImmunity(player, 0);
        }
        long now = player.level().getGameTime();
        if (cause == StopCause.EXHAUSTED) {
            // 体力耗尽：从这一刻上冷却（第 67 项：这是唯一会进冷却的路径），
            // 并让扫帚 / 魔法扫帚与技能一起冷却（第 66 项）。
            int ticks = Math.max(0, MozzarellaConfig.get().tonoHannaFloatCooldownSeconds) * 20;
            SREAbilityPlayerComponent.KEY.get(player).setSkillCooldown(SKILL_ID, ticks);
            player.getCooldowns().addCooldown(ModItems.BROOM, ticks);
            player.getCooldowns().addCooldown(ModItems.MAGIC_BROOM, ticks);
            ESCAPED.put(player.getUUID(), now + ticks);
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.tono_hanna.stamina_out"), true);
        } else {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.tono_hanna.float_off"), true);
        }
        // 收尾再把最终体力值同步一次，免得客户端停在最后一刻的中间值上。
        syncStamina(player, staminaOf(player));
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP,
                SoundSource.PLAYERS, 0.5f, 0.8f);
    }

    private enum StopCause {
        /** 玩家自己关的。 */
        MANUAL,
        /** 体力耗尽被强制退出。 */
        EXHAUSTED
    }

    // ==================== 每刻 ====================

    public static void serverTick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        List<UUID> dropped = new ArrayList<>();
        // 快照迭代：tick() 里的 stop() 会往 ACTIVE 里删条目，直接遍历 entrySet 会 CME
        for (Map.Entry<UUID, State> entry : new ArrayList<>(ACTIVE.entrySet())) {
            UUID id = entry.getKey();
            State state = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !GameUtils.isPlayerAliveAndSurvival(player)
                    || !TonoHannaRole.isTonoHanna(player)) {
                // 掉线 / 死了 / 已经不是汉娜了：清掉状态（人在线就把重力还回去）
                if (player != null) {
                    player.setNoGravity(false);
                    player.fallDistance = 0.0f;
                    if (MozzarellaConfig.get().tonoHannaInstinctImmunityWhileFloating) {
                        broadcastImmunity(player, 0);
                    }
                }
                dropped.add(id);
                continue;
            }
            tick(player, state);
        }
        if (!dropped.isEmpty()) {
            for (UUID id : dropped) {
                State state = ACTIVE.remove(id);
                if (state != null && state.escort != null) {
                    ServerPlayer escort = server.getPlayerList().getPlayer(state.escort);
                    if (escort != null) {
                        escort.setNoGravity(false);
                        escort.fallDistance = 0.0f;
                    }
                }
            }
        }
    }

    private static void tick(ServerPlayer player, State state) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();

        // 1) 高度：钉在开启时记下的那个高度上（第 76 项）。
        //    比之前"只当上限"严：客户端在收到 noGravity 之前会掉几刻，这里立刻把它拉回来，
        //    于是不会再出现"离地高度从 0.5 格慢慢变成 0"。
        holdHeight(player, state.hoverY);

        // 2) 体力：读真实值 → 扣 → 写回 → 同步给本人（第 62 项：宿主的体力条是本地的）
        float drain = staminaDrainPerTick(player);
        float stamina = staminaOf(player) - drain;
        if (stamina <= 0f) {
            setStamina(player, 0f);
            syncStamina(player, 0f);
            stop(player, StopCause.EXHAUSTED);
            return;
        }
        float capped = Math.min(stamina, maxStamina(player));
        setStamina(player, capped);
        syncStamina(player, capped);

        // 3) 直觉隐形：每秒续一次（被连带的那位同样要隐形，见第 120 项）
        boolean refreshImmunity = MozzarellaConfig.get().tonoHannaInstinctImmunityWhileFloating
                && now - state.lastImmunityTick >= IMMUNITY_REFRESH_TICKS;
        if (refreshImmunity) {
            state.lastImmunityTick = now;
            broadcastImmunity(player, IMMUNITY_GRANT_TICKS);
        }

        // 4) 第 68 项：连带出去的那位不再"持续跟随 2 格"——只在这里守住两点：
        //    人还在不在、以及同样不能上升。汉娜的飘浮一结束就一起释放。
        if (state.escort != null) {
            ServerPlayer escort = level.getServer() == null
                    ? null
                    : level.getServer().getPlayerList().getPlayer(state.escort);
            if (escort == null || !GameUtils.isPlayerAliveAndSurvival(escort)
                    || escort.serverLevel() != level) {
                releaseEscort(player, state, false);
            } else {
                holdHeight(escort, state.escortCapY);
                // 第 120 项：被连带飘浮的人**也要在直觉里隐形**——他正和汉娜一起飘着，
                // 却还被人透视着轮廓的话，连带就白带了。续期节拍与汉娜本人同步。
                if (refreshImmunity) {
                    broadcastImmunity(escort, IMMUNITY_GRANT_TICKS);
                }
            }
        }
    }

    /**
     * 把玩家钉在 {@code targetY} 这个高度上（第 76 项）：低了往上拉、高了往下压，
     * 容差 {@value #HOLD_TOLERANCE} 格以内不动手——免得稳定悬停时还每刻发位置包。
     */
    private static void holdHeight(ServerPlayer player, double targetY) {
        if (Math.abs(player.getY() - targetY) <= HOLD_TOLERANCE) {
            return;
        }
        player.teleportTo(player.serverLevel(), player.getX(), targetY, player.getZ(),
                player.getYRot(), player.getXRot());
        player.fallDistance = 0.0f;
    }

    // ==================== 飘浮速度（第 79 / 88 项） ====================

    /**
     * 这个玩家此刻是不是"飘浮中的汉娜"——给 {@code TonoHannaFloatSpeedMixin} 判速用。
     *
     * <p>服务端读内存里的 {@link #ACTIVE}（权威）；客户端没有那份状态，就靠同步过来的
     * {@code noGravity}（{@code Entity} 的同步字段）+ 职业 id 判断——只有本技能会把玩家的重力关掉，
     * 组合起来足够唯一。</p>
     */
    public static boolean isFloatingForSpeed(net.minecraft.world.entity.player.Player player) {
        if (player == null) {
            return false;
        }
        if (player instanceof ServerPlayer sp) {
            return ACTIVE.containsKey(sp.getUUID());
        }
        return player.isNoGravity() && TonoHannaRole.isTonoHanna(player);
    }

    // ==================== 体力 ====================

    /** 空手 / 扫帚 / 魔法扫帚 三档消耗倍率（主手或副手拿着就算），数值来自配置的百分比。 */
    public static double multiplier(ServerPlayer player) {
        if (player == null) {
            return MozzarellaConfig.get().tonoHannaDrainPctNoBroom / 100.0;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.is(ModItems.MAGIC_BROOM) || off.is(ModItems.MAGIC_BROOM)) {
            return MozzarellaConfig.get().tonoHannaDrainPctMagicBroom / 100.0;
        }
        if (main.is(ModItems.BROOM) || off.is(ModItems.BROOM)) {
            return MozzarellaConfig.get().tonoHannaDrainPctBroom / 100.0;
        }
        return MozzarellaConfig.get().tonoHannaDrainPctNoBroom / 100.0;
    }

    private static boolean holdsMagicBroom(ServerPlayer player) {
        return MozzarellaConfig.get().tonoHannaEscortRadiusBlocks > 0
                && (player.getMainHandItem().is(ModItems.MAGIC_BROOM)
                        || player.getOffhandItem().is(ModItems.MAGIC_BROOM));
    }

    /**
     * 这一局该怎么扣体力：宿主那条逻辑"不疾跑就回 0.4/刻、疾跑则扣 1/刻"照旧在跑，
     * 所以这里把它一并补偿掉，让<b>净</b>消耗正好等于倍率本身。
     */
    private static float staminaDrainPerTick(ServerPlayer player) {
        float hostDelta;
        if (player.isSprinting()) {
            hostDelta = -1.0f;
        } else {
            hostDelta = 0.4f * ModEffects.getStaminaRecoveryMultiplier(player);
        }
        return hostDelta + (float) multiplier(player);
    }

    private static float staminaOf(ServerPlayer player) {
        return ((PlayerStaminaGetter) player).starrailexpress$getStamina();
    }

    private static void setStamina(ServerPlayer player, float value) {
        ((PlayerStaminaGetter) player).starrailexpress$setStamina(value);
    }

    /**
     * 把服务端的真实体力值单发给本人（第 62 项）。
     *
     * <p>宿主只在调试指令 {@code /stamina} 里发过 {@code StaminaS2CPacket}，正常对局中体力条
     * 读的是<b>客户端自己那份</b>{@code sprintingTicks}（客户端也跑同一份 {@code aiStep} 逻辑，
     * 按自己的疾跑状态加减）。我们飘浮期间是在服务端扣体力，客户端那份完全不知情，
     * 于是它还在按"没疾跑"每刻 +0.4 往满里回——体力条一直是满的，人却被"体力耗尽"踢出飘浮。
     * 每刻发一条真值过去，客户端那份立刻被覆盖，条子与真实消耗一致。</p>
     */
    private static void syncStamina(ServerPlayer player, float value) {
        if (player.getServer() == null) {
            return;
        }
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new io.wifi.starrailexpress.network.packet.StaminaS2CPacket(value));
    }

    /** 这个职业的体力上限（含增益药水那套倍率），与宿主 {@code PlayerEntityMixin} 同一口径。 */
    private static float maxStamina(ServerPlayer player) {
        SRERole current = SRERoleWorldComponent.KEY.get(player.level()).getRole(player);
        int max = current == null ? 0 : current.getMaxSprintTime(player);
        if (max <= 0 || max == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE / 4f;
        }
        return max * ModEffects.getStaminaCapacityMultiplier(player);
    }

    // ==================== 魔法扫帚：连带抬人 ====================

    /**
     * 第 68 项：在<b>开启飘浮的那一刻</b>，把半径内最近的一名玩家一起抬起来。
     *
     * <p>只在开启时抓一次：之后即使有人走进 2 格也不会上钩，已经抬起来的那位走远也不脱钩
     * （用户口径："赋予进入飘浮的那一刻 2 格内最近的 1 位玩家同样的飘浮状态，
     * 而非在飘浮期间持续保持于 2 格内"）。释放只有三种：汉娜的飘浮结束、对方死亡、对方掉线。</p>
     */
    private static void attachEscortIfAny(ServerPlayer player, State state) {
        if (!holdsMagicBroom(player)) {
            return;
        }
        double radius = MozzarellaConfig.get().tonoHannaEscortRadiusBlocks;
        if (radius <= 0) {
            return;
        }
        ServerPlayer nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other == player || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            double d = other.distanceToSqr(player);
            if (d <= radius * radius && d < best) {
                best = d;
                nearest = other;
            }
        }
        if (nearest == null) {
            return;
        }
        double y = nearest.getY();
        if (nearest.onGround()) {
            y += ASCEND_LIMIT;
            nearest.teleportTo(nearest.serverLevel(), nearest.getX(), y, nearest.getZ(),
                    nearest.getYRot(), nearest.getXRot());
        }
        state.escort = nearest.getUUID();
        state.escortCapY = y; // 第 76 项同款：被抬起那位也钉在这个高度上
        nearest.setNoGravity(true);
        nearest.fallDistance = 0.0f;
        // 第 120 项：连带开始的那一刻就让他隐形（之后每刻的续期在 floatTick 里）
        if (MozzarellaConfig.get().tonoHannaInstinctImmunityWhileFloating) {
            broadcastImmunity(nearest, IMMUNITY_GRANT_TICKS);
        }
        nearest.displayClientMessage(
                Component.translatable("message.mozzarella.tono_hanna.escort_lifted"), true);
    }

    private static void releaseEscort(ServerPlayer player, State state, boolean notify) {
        if (state.escort == null) {
            return;
        }
        UUID id = state.escort;
        state.escort = null;
        ServerPlayer escort = player.level().getServer() == null ? null
                : player.level().getServer().getPlayerList().getPlayer(id);
        if (escort == null) {
            return;
        }
        escort.setNoGravity(false);
        escort.fallDistance = 0.0f;
        // 第 120 项：连带结束 → 收回他的"直觉隐形"
        broadcastImmunity(escort, 0);
        if (notify) {
            escort.displayClientMessage(
                    Component.translatable("message.mozzarella.tono_hanna.escort_released"), true);
        }
    }

    // ==================== 直觉隐形（复用亡命凑so那条广播链路） ====================

    /**
     * 广播"这位玩家在直觉里看不见/恢复可见"。
     *
     * <p>直觉高亮算在<b>观察者自己的客户端</b>上，服务端改不了别人的画面，只能把状态发出去：
     * {@code remainingTicks = 0} 表示撤销。客户端记账在
     * {@code com.mozzarella.role.InstinctImmunityClientState}，
     * 短路点由 {@code MozzarellaClient#registerLooseInstinctImmunity} 注册（全职业共用）。</p>
     */
    private static void broadcastImmunity(ServerPlayer player, int remainingTicks) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        InstinctImmunityPayload payload = new InstinctImmunityPayload(player.getUUID(), remainingTicks);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    // ==================== 清理 ====================

    /** 玩家死亡：立刻收工（尸体不该继续飘）。 */
    public static void onPlayerDeath(ServerPlayer player) {
        if (!ACTIVE.containsKey(player.getUUID())) {
            return;
        }
        stop(player, StopCause.MANUAL);
    }

    /** 对局开始 / 结束：全场清干净。 */
    public static void reset(MinecraftServer server) {
        ACTIVE.clear();
        ESCAPED.clear();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.setNoGravity(false);
        }
    }

    /** 只在服务端有意义的查询：这位玩家此刻是否在飘浮。 */
    public static boolean isFloating(ServerPlayer player) {
        return player != null && ACTIVE.containsKey(player.getUUID());
    }
}
