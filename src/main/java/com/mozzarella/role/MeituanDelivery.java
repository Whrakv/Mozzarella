package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.MotorcycleEntity;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.block_entity.PlateTrayBlockEntity;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeath;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowPlayerWin;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.modes.funny.SRERoleRotationGameMode;
import io.wifi.starrailexpress.index.TMMBlocks;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 外卖员的事件接线。所有状态都写在 {@link MeituanOrders}，这里只负责把宿主/原版事件挂上去：
 *
 * <ul>
 *   <li><b>开局</b>：重置账本，给外卖员之外的所有存活玩家发「订单机」（先清旧的后发新的；
 *       轮抽模式真职业就位后才补发，见 {@link #register()}）。</li>
 *   <li><b>结算</b>：订单全清（按配置退款），场上外卖摩托全部移除。</li>
 *   <li><b>免伤</b>：身负订单且 {@code meituanKillableWhileDelivering} 关闭时，
 *       否决除「掉出列车 / 挂机超时」之外的一切死亡（超时死因走 forceKillPlayer，不受此限）；
 *       这次被挡下的攻击同时触发需求 6 的后果——送回出生房间 + 按攻击者阵容拉黑
 *       （见 {@link MeituanOrders#punishBlockedAttack}）。</li>
 *   <li><b>死亡</b>：外卖员死 → 订单全作废；顾客死 → 只取消他的单。失去职业操守后被杀
 *       就是普通死亡，不传送、不拉黑。</li>
 *   <li><b>右键顾客</b>：交付（见 {@link MeituanOrders#deliver}）。</li>
 *   <li><b>右键托盘</b>：取货（见 {@link MeituanOrders#pickupFromTray}），空手才抢这次交互。</li>
 *   <li><b>每 tick</b>：超时引擎。</li>
 *   <li><b>胜利</b>：{@link MeituanOrders#isWinner}（AllowPlayerWin 只对外卖员返回 TRUE/FALSE）。</li>
 * </ul>
 */
public final class MeituanDelivery {

    /**
     * Bug 174：外卖员<b>开局</b>初始金币。只在"真正开局分配"时发（详见
     * {@link #grantStartCoinsIfFresh}）；中途换职（/changeRole、各类变换）不再补发/重置。
     */
    private static final int MEITUAN_START_COINS = 20;

    /** Bug 174：本局内刚被卸过职的玩家 → 卸职那一刻的余额（中途换职不发初始金币的依据）。 */
    private record SwitchBalance(int balance, long removedGameTime, boolean removedWhileRunning) {
    }

    /** 玩家 UUID → 最近一次卸职快照。只在同一次换职的短窗口内有效，开局/结算整场清空。 */
    private static final java.util.Map<java.util.UUID, SwitchBalance> SWITCH_BALANCE =
            new java.util.HashMap<>();

    /** 换职窗口（tick）：卸职与下一次分配相距超过这么久就不再认作"同一次换职"。 */
    private static final long SWITCH_WINDOW_TICKS = 100;

    /** 本局是否已发过订单机。以"确实找到外卖员并分发"为准（轮抽占位阶段不算，见 {@link #register()}）。 */
    private static boolean machinesDistributedThisGame = false;

    private MeituanDelivery() {
    }

    public static void register() {
        // 开局：重置账本 + 发订单机（Bug 修复 5：本局没有外卖员时不分发订单机）
        OnGameStarted.EVENT.register(world -> {
            MeituanOrders.reset(world.getServer());
            // Bug 174：新一局的卸职快照从零开始（避免把上一局中途换职的账带到开局分配）
            SWITCH_BALANCE.clear();
            machinesDistributedThisGame = false;
            distributeOrderMachines(world.getServer());
        });

        // 1.13.2.25 兜底：OnGameInitialized 在宿主 initializeGame 的最开头触发（早于 OnGameStarted、
        // 早于角色分配），这里再挂一道同样的账本重置。两条事件都在"新一局开始"这条路径上，
        // 少一条都不会让上一局的订单、超时递增计数（罚金）与死线带进新一局；reset 本身幂等。
        io.wifi.starrailexpress.event.OnGameInitialized.EVENT
                .register(world -> MeituanOrders.reset(world.getServer()));

        // 轮选类模式补发订单机（用户 2026/9/30 的检查：原来只认闪电轮抽）。
        // 宿主的闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者四种模式都在 initializeGame 先给全员塞
        // 占位角色 CUSTOM_PENDING、轮选或选择结束才发真职业，而 OnGameStarted 是在那之前触发的
        // （外卖员那时查不到 → 一台订单机都不发）；这四种模式发完真职业后会手动触发一次
        // OnGameTrueStarted，故这里统一补一次。普通模式的同名事件是"安全时间结束"，
        // 被 machinesDistributedThisGame 挡住（普通模式开局就已分发完）；
        // "场上没有外卖员"的情况同样由该标志挡住，不会重复扫。
        OnGameTrueStarted.EVENT.register(world -> distributeOrderMachines(world.getServer()));

        // 结算：清订单 + 清摩托（裁定 7：对局结束清除下单/透视/摩托等数据）。
        // Bug 修复 34：死亡外卖员<b>判败</b>（用户裁定）——不做 OnGameEnd 补判，isWinner 内按死亡返回 false。
        OnGameEnd.EVENT.register((serverLevel, gameCCA) -> {
            MeituanOrders.onGameEnd(serverLevel.getServer());
            SWITCH_BALANCE.clear(); // Bug 174：结算同样清掉卸职快照
            for (ServerLevel lvl : serverLevel.getServer().getAllLevels()) {
                for (MotorcycleEntity bike : lvl.getEntities(ModEntities.MOTORCYCLE, b -> true)) {
                    bike.discard();
                }
            }
        });

        // 免伤（Bug 修复 125/126 重做）：掉出列车与挂机超时除外（Bug 20：只认自己名下的订单）。
        // 宿主击杀管线顺序：role.allowDeath → AllowPlayerDeath → AllowPlayerDeathWithKiller →
        //   护甲检查（破盾 FX：音效 item.psycho.armour + actionbar「你的盾被破坏了」）→
        //   AfterShieldAllowPlayerDeath → AfterShieldAllowPlayerDeathWithKiller。
        // 旧实现两个 AfterShield* 都挂，且都会 return false——宿主<b>先调无 killer 版本</b>，
        // 它一拦就把管线短路，带 killer 的版本（要给攻击者发提示的那份）根本执行不到
        // （Bug 160：攻击者看不到「你无法杀死……」）。宿主对无 killer 死亡（毒/环境）同样会
        // 以 killer=null 走 WithKiller 版本，故<b>只挂 AfterShieldAllowPlayerDeathWithKiller 一个</b>：
        // 拦截与破盾 FX 都在这份里做，攻击者提示只在 killer 非空时发。
        io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller.EVENT
                .register((victim, killer, reason) -> {
                    if (shouldBlock(victim, reason)) {
                        playShieldFeedback(victim);
                        // 1.13.0.6/0.7：命中配送中的外卖员且伤害被抵挡（破盾音效触发）时，
                        // 攻击者快捷栏也要知道为什么杀不死（Bug 修复 160）。
                        notifyAttacker(killer);
                        // 需求 6（语义纠正，用户裁定）：所谓「外卖员被击杀」指的是
                        // <b>有职业操守时受到攻击、被职业操守挡下</b>这一次——就是本分支，
                        // 而不是"失去操守后被杀"（那是完全正常的死亡）。故后果（送回出生房间 +
                        // 按攻击者阵容拉黑）挂在这里；旧实现挂在 OnPlayerDeathWithKiller 上
                        // 配合 hasLostIntegrity 判断，已被删除。
                        if (victim instanceof ServerPlayer shielded) {
                            MeituanOrders.punishBlockedAttack(shielded, killer);
                        }
                        return false;
                    }
                    return true;
                });

        // 死亡善后（Bug 修复 35：脱下外卖员服装；95：只作废该外卖员自己的订单）
        // 需求 6 纠正后：失去职业操守后被杀 = 正常死亡，这里不再有任何"额外惩罚"接线
        // （原先挂在 OnPlayerDeathWithKiller 上的送回房间 / 拉黑已移到上面的挡下分支）。
        OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof ServerPlayer sp) {
                if (MeituanRole.isMeituan(sp)) {
                    MeituanOrders.removeSuit(sp);
                    MeituanOrders.cancelMeituanOrders(sp, sp.getServer());
                } else {
                    MeituanOrders.cancelCustomerOrders(sp.getUUID(), sp.getServer());
                }
            }
        });

        // Bug 修复 77（用户裁定）：外卖员被互换/卸下职业 → 名下订单直接作废并提示顾客，不继承；
        // 同时脱下外卖服。
        org.agmas.harpymodloader.events.ModdedRoleRemoved.EVENT.register((player, role) -> {
            if (role != null && MeituanRole.isMeituan(role) && player instanceof ServerPlayer sp) {
                MeituanOrders.removeSuit(sp);
                MeituanOrders.cancelMeituanOrders(sp, sp.getServer());
            }
        });

        // Bug 174：外卖员初始 20 金币只在"真正开局分配"时发，中途换职不再重置为 20。
        //
        // 机制：宿主的角色分配监听器（ModRolesInitialEventRegister）会在每次 ModdedRoleAssigned
        // 时按角色的 initialCoinCount 无条件 setBalance——MeituanRole 已撤掉 setInitialCoinCount，
        // 宿主不再碰余额；这里自己按"是不是中途换职"决定发不发 20：
        //  - 中途换职（/changeRole、变换等）：先触发 ModdedRoleRemoved → 记一份"卸职快照"，
        //    紧接着的分配若是外卖员 → 快照仍在窗口内 → 不补发（余额原样保留在玩家身上）；
        //  - 开局真正分配：该玩家本局没有先被卸过职（无快照）→ 发 20。
        // 互换类（addRole 直覆盖不触发这两个事件，见 Bug 122）本来就不会被宿主重置金币，
        // 这里同样不掺和。
        org.agmas.harpymodloader.events.ModdedRoleRemoved.EVENT.register((player, role) -> {
            if (!(player instanceof ServerPlayer sp) || role == null) {
                return;
            }
            // 卸职那一刻快照余额（含"是否在对局中"与时刻），换职窗口内作中途判定依据
            io.wifi.starrailexpress.cca.SREGameWorldComponent gw =
                    io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(sp.level());
            boolean running = gw != null && gw.isRunning();
            SWITCH_BALANCE.put(sp.getUUID(),
                    new SwitchBalance(io.wifi.starrailexpress.cca.SREPlayerShopComponent.KEY.get(sp).balance,
                            sp.level().getGameTime(), running));
        });
        org.agmas.harpymodloader.events.ModdedRoleAssigned.EVENT.register((player, role) -> {
            if (!(player instanceof ServerPlayer sp) || role == null || !MeituanRole.isMeituan(role)) {
                return;
            }
            SwitchBalance snap = SWITCH_BALANCE.remove(sp.getUUID());
            if (snap != null && snap.removedWhileRunning()
                    && sp.level().getGameTime() - snap.removedGameTime() < SWITCH_WINDOW_TICKS) {
                return; // 中途换职：不发初始金币，余额保持换职前（宿主已不重置）
            }
            grantStartCoinsIfFresh(sp);
        });

        // Bug 修复 61：不再在职业变化时推送订单机报价（会误弹购买界面）；
        // 玩家主动使用订单机时服务端现算推送。

        // 右键顾客 = 交付
        UseEntityCallback.EVENT.register(MeituanDelivery::onUsePlayer);

        // 右键托盘 = 取货
        UseBlockCallback.EVENT.register(MeituanDelivery::onUseBlock);

        // 右键空气：外卖员对"待确认订单"表态（1.13.2.12 需求 5）
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register(MeituanDelivery::onUseItem);

        // 超时引擎 + 服装切换
        ServerTickEvents.END_SERVER_TICK.register(MeituanOrders::tick);

        // 胜利：跟随「完成交付次数最多」的顾客（含独立中立顾客的递归判定）
        AllowPlayerWin.EVENT.register((world, player, playerRole, winStatus, roundEnd, gameComponent) -> {
            if (!MeituanRole.isMeituan(playerRole)) {
                return TrueFalseResult.PASS;
            }
            return MeituanOrders.isWinner(world, player, playerRole, winStatus, roundEnd, gameComponent)
                    ? TrueFalseResult.TRUE
                    : TrueFalseResult.FALSE;
        });
    }

    private static void removeOrderMachines(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.is(ModItems.ORDER_MACHINE)) {
                p.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    /**
     * 给外卖员之外的所有玩家发「订单机」（先清旧的后发新的）。幂等：每局只发一次，
     * 且只在<b>确实找到外卖员</b>时算作已分发（轮抽占位阶段查不到外卖员 → 不消耗次数，
     * 等真职业就位后的 {@code OnGameTrueStarted} 补发）。中途换职进外卖员不在此列
     * （订单机是"开局人手一个"的道具，非换职补给）。
     */
    private static void distributeOrderMachines(MinecraftServer server) {
        if (machinesDistributedThisGame || server == null) {
            return;
        }
        if (MeituanOrders.findMeituan(server) == null) {
            return;
        }
        machinesDistributedThisGame = true;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            removeOrderMachines(p);
            if (MeituanRole.isMeituan(p)) {
                continue;
            }
            ItemStack machine = new ItemStack(ModItems.ORDER_MACHINE);
            if (!p.getInventory().add(machine)) {
                p.drop(machine, false);
            }
        }
    }

    /**
     * Bug 174：开局分配 → 发外卖员初始 20 金币。口径与可可（{@code CocoLogic.onRoleAssigned}）
     * 一致：只做"低于 20 抬到 20"的保底，不覆盖玩家已有的余额。
     */
    private static void grantStartCoinsIfFresh(ServerPlayer meituan) {
        io.wifi.starrailexpress.cca.SREPlayerShopComponent shop =
                io.wifi.starrailexpress.cca.SREPlayerShopComponent.KEY.get(meituan);
        if (shop.balance < MEITUAN_START_COINS) {
            shop.setBalance(MEITUAN_START_COINS);
        }
    }

    /**
     * 配送免疫判定（Bug 125/126）：是外卖员、未开"可被杀"开关、且死因非豁免（掉车/挂机）→ 拦截这次死亡。
     *
     * <p><b>第 2 项（1.14.0.0）改动</b>：职业操守现在是<b>常驻</b>的——<b>无论有没有进行中的订单都免疫致死</b>
     * （旧实现是"仅有订单时免疫"）。拒单仍然会永久失去职业操守，失去后照常被杀。</p>
     */
    private static boolean shouldBlock(Player victim, ResourceLocation reason) {
        if (!(victim instanceof ServerPlayer sp) || !MeituanRole.isMeituan(sp)) {
            return false;
        }
        if (MozzarellaConfig.get().meituanKillableWhileDelivering
                || MeituanOrders.hasLostIntegrity(sp.getUUID())) { // 拒过单 → 不再免疫致死
            return false;
        }
        return !isExempt(reason);
    }

    /** 配送被致死攻击时的护盾反馈：宿主同款破盾音效 + 快捷栏「职业操守」（仅外卖员本人可闻）。 */
    private static void playShieldFeedback(Player victim) {
        if (!(victim instanceof ServerPlayer sp)) {
            return;
        }
        sp.playNotifySound(io.wifi.starrailexpress.index.TMMSounds.ITEM_PSYCHO_ARMOUR,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
        sp.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.unstoppable"), true);
    }

    /**
     * 1.13.0.6（Bug 修复 160）：配送免疫被触发、外卖员未死时，给<b>动手的攻击者</b>
     * 也发一条快捷栏提示——他那一击打在了"势不可挡"的外卖员身上，不是他没打中。
     * 无击杀者（毒/环境致死被挡）或击杀者不是玩家时不发。
     */
    private static void notifyAttacker(Player killer) {
        if (killer == null || !(killer instanceof ServerPlayer attacker)) {
            return;
        }
        attacker.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.cant_kill_delivering"), true);
    }

    private static boolean isExempt(ResourceLocation reason) {
        return reason != null
                && (reason.equals(GameConstants.DeathReasons.FELL_OUT_OF_TRAIN)
                        || reason.equals(GameConstants.DeathReasons.DEATH_AFK));
    }

    /** 右键玩家：外卖员手持货箱交付；其他玩家手持货箱 = 把箱内货物给予目标（Bug 93）。 */
    private static InteractionResult onUsePlayer(Player player, Level level, InteractionHand hand,
            Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND
                || !(player instanceof ServerPlayer sp) || !(entity instanceof ServerPlayer target)) {
            return InteractionResult.PASS;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(sp) || !GameUtils.isPlayerAliveAndSurvival(target)) {
            return InteractionResult.PASS;
        }
        ItemStack held = sp.getMainHandItem();
        if (!held.is(ModItems.MEITUAN_GOODS)) {
            return InteractionResult.PASS; // 手上不是货箱：不拦
        }
        if (MeituanRole.isMeituan(sp)) {
            // 外卖员：手持货箱右键 = 交付（错误目标在 deliver 里提示）
            return MeituanOrders.deliver(sp, target) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        // Bug 修复 93：其他玩家手持货箱右键玩家 = 把箱内货物给予目标
        return MeituanOrders.giveGoodsTo(sp, target) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /**
     * 右键（使用物品）：外卖员手持<b>【接单机】</b>右键 → 打开「接单机」窗口（第 136 项）。
     *
     * <p>旧版这里是"右键空气 = 接单、潜行 + 右键 = 拒单"的备选路径。用户口径改掉了它：
     * <b>空手不再能确认是否接取订单</b>——接单/拒单只能在【接单机】的窗口里点。</p>
     */
    private static net.minecraft.world.InteractionResultHolder<ItemStack> onUseItem(Player player, Level level,
            InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND
                || !(player instanceof ServerPlayer sp) || !MeituanRole.isMeituan(sp)) {
            return net.minecraft.world.InteractionResultHolder.pass(stack);
        }
        if (!stack.is(com.mozzarella.item.ModItems.ORDER_ACCEPTOR)) {
            return net.minecraft.world.InteractionResultHolder.pass(stack); // 手上不是接单机：不拦
        }
        MeituanOrders.openOrderBoard(sp);
        return net.minecraft.world.InteractionResultHolder.success(stack);
    }

    /** 右键方块：外卖员从食物 / 饮料托盘取货（空手才抢这次交互）。 */
    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand,
            BlockHitResult hitResult) {
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer meituan)) {
            return InteractionResult.PASS;
        }
        if (!MeituanRole.isMeituan(meituan) || !GameUtils.isPlayerAliveAndSurvival(meituan)) {
            return InteractionResult.PASS;
        }
        // 空手才拦截：手上拿着东西时（防毒药瓶等）照常走托盘默认行为
        if (!meituan.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hitResult.getBlockPos();
        BlockState state = level.getBlockState(pos);
        boolean food = state.is(TMMBlocks.FOOD_PLATTER);
        boolean drink = state.is(TMMBlocks.DRINK_TRAY);
        if (!food && !drink) {
            return InteractionResult.PASS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof PlateTrayBlockEntity tray)) {
            return InteractionResult.PASS;
        }
        return MeituanOrders.pickupFromTray(meituan, tray, food) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}
