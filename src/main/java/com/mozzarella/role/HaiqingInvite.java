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
import com.mozzarella.network.HaiqingGuidanceSelectPayload;
import com.mozzarella.network.OpenHaiqingGuidanceSelectPayload;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * 【命运的指引】的选择与互换（2.4.0 改成"选 2 名存活玩家互换身份"）。
 *
 * <p>右键【命运的指引】→ 打开玩家选择窗口 → <b>勾选 2 名存活玩家</b> → 确认。之后分两条路：</p>
 * <ol>
 *   <li><b>特例（沿用旧版邀请流程）</b>：选中的两人里有<b>命运少女本人</b>和一名
 *       <b>杀手阵营 / 杀手中立阵营</b>的队友 → 给该队友发一张【命运的指引？】与 actionbar 提示，
 *       由他<b>右键邀请函</b>确认后才真正互换（见 {@link #accept}，与 1.13.2 的旧流程完全一致：
 *       互换身份 / 物品 / 金币，邀请者获得 {@code haiqingGuidanceSwapReward} 金币，
 *       【宿命回响】次数 +1）。</li>
 *   <li><b>其余组合</b>：按阵营互斥矩阵（{@link HaiqingFactions#canSwap}）判定，
 *       合法就<b>立刻</b>互换这两人的身份（走 {@link HaiqingSwap#perform}，与旧版同一套互换实现），
 *       不合法就给发起者一条<b>固定文案</b>的提示（{@code message.mozzarella.haiqing.swap_incompatible}），
 *       什么也不消耗。</li>
 * </ol>
 *
 * <p>几个刻意的决定：</p>
 * <ul>
 *   <li><b>谁被选中由服务端复核</b>：候选名单（全部存活玩家）由服务端算好发下去，
 *       客户端点完只是提议，服务端再校验一遍（两人仍存活、不是同一人、矩阵允许）。</li>
 *   <li><b>一次互换消耗一张【命运的指引】</b>：与旧版"发邀请时消耗手上那张"一致——
 *       否则一张道具可以无限次换人。发不出邀请 / 矩阵不合法时<b>不消耗</b>。</li>
 *   <li><b>被邀请者死亡 / 换职 / 离线，或邀请者不再是命运少女</b> → 邀请作废
 *       （邀请函留着也没用，使用时会给一句提示）。</li>
 * </ul>
 */
public final class HaiqingInvite {

    /** 命运少女职业色 #A0CBF5。 */
    private static final int MAIDEN_COLOR = 0xA0CBF5;

    /** 被邀请的杀手 → 邀请他的命运少女。 */
    private static final Map<UUID, UUID> INVITES = new HashMap<>();

    /** 已经发出过邀请、正在等对方接受的那些邀请者（用于"她手上那张已经消耗掉"的判定提示）。 */
    private static final Set<UUID> PENDING = new HashSet<>();

    private HaiqingInvite() {
    }

    /** 注册 C2S/S2C 包与收包处理（在 {@code MozzarellaMod.onInitialize} 里调一次）。 */
    public static void register() {
        // 先注册包类型、再注册收包器：顺序反了服务端会起不来（上一个大版本的教训）。
        PayloadTypeRegistry.playS2C().register(OpenHaiqingGuidanceSelectPayload.TYPE,
                OpenHaiqingGuidanceSelectPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HaiqingGuidanceSelectPayload.TYPE,
                HaiqingGuidanceSelectPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HaiqingGuidanceSelectPayload.TYPE,
                (payload, context) -> select(context.player(), payload.first(), payload.second()));
    }

    /** 开局 / 结算：邀请关系清空。 */
    public static void clear() {
        INVITES.clear();
        PENDING.clear();
    }

    // ==================== 第一步：她挑两个人 ====================

    /**
     * 右键【命运的指引】：把<b>全部存活玩家</b>（含她自己，特例需要选中她本人）推给客户端开窗口。
     */
    public static void openSelect(ServerPlayer maiden) {
        if (!HaiqingTransfer.isMaiden(maiden)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        if (game == null) {
            return;
        }
        List<OpenHaiqingGuidanceSelectPayload.Entry> entries = new ArrayList<>();
        // 候选 = 场上全部存活玩家（含她自己）：特例"她自己 + 杀手队友"需要能选中她本人。
        for (ServerPlayer other : maiden.serverLevel().getServer().getPlayerList().getPlayers()) {
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            entries.add(new OpenHaiqingGuidanceSelectPayload.Entry(other.getUUID(),
                    other.getGameProfile().getName()));
        }
        if (entries.size() < 2) {
            // 凑不出两个人：换谁都没意义
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.swap_need_two"), true);
            return;
        }
        ServerPlayNetworking.send(maiden, new OpenHaiqingGuidanceSelectPayload(entries));
    }

    /**
     * 收到客户端的选择（两人）并执行。
     *
     * @param maiden  发起者（必须仍是命运少女、且手上还有【命运的指引】）
     * @param firstId 选中的第一名玩家
     * @param secondId 选中的第二名玩家
     */
    public static void select(ServerPlayer maiden, UUID firstId, UUID secondId) {
        if (!HaiqingTransfer.isMaiden(maiden) || firstId == null || secondId == null) {
            return;
        }
        if (!holdsGuidance(maiden)) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_not_held"), true);
            return;
        }
        if (firstId.equals(secondId)) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.swap_need_two"), true);
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        MinecraftServer server = maiden.serverLevel().getServer();
        ServerPlayer first = server.getPlayerList().getPlayer(firstId);
        ServerPlayer second = server.getPlayerList().getPlayer(secondId);
        // 服务端二次校验：两人都还在、都存活
        if (game == null || first == null || second == null
                || !GameUtils.isPlayerAliveAndSurvival(first)
                || !GameUtils.isPlayerAliveAndSurvival(second)) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_lost"), true);
            return;
        }

        // 特例：命运少女本人 + 杀手阵营/杀手中立阵营的队友 → 旧版邀请函流程（不在这里直接换）
        ServerPlayer inviteTarget = teammateForInvite(maiden, first, second, game);
        if (inviteTarget != null) {
            sendInvite(maiden, inviteTarget);
            return;
        }

        // 其余组合：按阵营互斥矩阵判定，合法才互换
        if (!HaiqingFactions.canSwap(game.getRole(first), game.getRole(second))) {
            maiden.displayClientMessage(
                    colored("message.mozzarella.haiqing.swap_incompatible"), true);
            return;
        }
        consumeOneGuidance(maiden);
        // 复用旧版互换实现（身份 + 整包物品 + 金币 + 音效 + 冷却锁 + 身份介绍）
        HaiqingSwap.perform(first, second, game);
    }

    /**
     * 特例判定：选中的两人是"命运少女本人 + 一名杀手阵营 / 杀手中立阵营的队友"时，返回那名队友
     * （即邀请对象）；不构成特例则返回 {@code null}。
     */
    private static ServerPlayer teammateForInvite(ServerPlayer maiden, ServerPlayer first,
            ServerPlayer second, SREGameWorldComponent game) {
        if (first.getUUID().equals(maiden.getUUID()) && isValidInviteTarget(second, game)) {
            return second;
        }
        if (second.getUUID().equals(maiden.getUUID()) && isValidInviteTarget(first, game)) {
            return first;
        }
        return null;
    }

    // ==================== 特例第二步：发邀请 / 对方接受 ====================

    /** 特例的正规流程：消耗她手上那张【命运的指引】，把【命运的指引？】发给队友并登记邀请关系。 */
    private static void sendInvite(ServerPlayer maiden, ServerPlayer target) {
        // 消耗手上的那一张（手上没有就整包找一张；前面已判过 holdsGuidance，这里正常必能找到）
        consumeOneGuidance(maiden);

        ItemStack invite = new ItemStack(ModItems.FATE_GUIDANCE_INVITE);
        if (!target.getInventory().add(invite)) {
            target.drop(invite, false);
        }
        INVITES.put(target.getUUID(), maiden.getUUID());
        PENDING.add(maiden.getUUID());

        // 对方：actionbar 提示（被邀请者一定是杀手阵营玩家，局内存活玩家看不到聊天栏）
        target.displayClientMessage(Component.translatable("message.mozzarella.haiqing.guidance_invite_title"), true);
        target.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.4F);
        maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_invite_sent",
                target.getGameProfile().getName()), true);
    }

    /**
     * 持有者右键【命运的指引？】接受邀请。
     *
     * @return true = 这次右键被吃掉（无论成功还是给了提示）
     */
    public static boolean accept(ServerPlayer target) {
        UUID maidenId = INVITES.get(target.getUUID());
        if (maidenId == null) {
            target.displayClientMessage(colored("message.mozzarella.haiqing.guidance_invite_expired"), true);
            return true;
        }
        MinecraftServer server = target.serverLevel().getServer();
        ServerPlayer maiden = server.getPlayerList().getPlayer(maidenId);
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        // 邀请者必须还在、还是命运少女、且对方仍是合法杀手目标（她可能已经死/被换职）
        if (game == null || maiden == null || !GameUtils.isPlayerAliveAndSurvival(maiden)
                || !HaiqingTransfer.isMaiden(maiden)
                || !isValidInviteTarget(target, game)) {
            INVITES.remove(target.getUUID());
            PENDING.remove(maidenId);
            target.displayClientMessage(colored("message.mozzarella.haiqing.guidance_invite_expired"), true);
            return true;
        }

        INVITES.remove(target.getUUID());
        PENDING.remove(maidenId);
        // 无视距离：不再做任何位置/朝向校验，直接让 HaiqingSwap 执行互换
        HaiqingSwap.perform(maiden, target, game);

        // 互换已成立，双方背包（含副手）里残留的【命运的指引？】一律清掉：互换会交换整包物品，
        // 那张邀请函会连同别的物品一起换到新主人手上，而邀请已经用过——留着就是一张永远用不掉的废纸。
        clearInviteCards(maiden);
        clearInviteCards(target);
        // 邀请/被邀请关系随身份互换一起作废：除了上面清掉的那条，两人各自可能挂着的
        // "我邀请了别人 / 别人邀请了我"记录同样失去意义，一并清干净。
        INVITES.remove(maiden.getUUID());
        PENDING.remove(target.getUUID());

        // 互换会交换双方余额，所以这 60 金币放在互换之后发给"发出邀请的那位"
        int reward = Math.max(0, MozzarellaConfig.get().haiqingGuidanceSwapReward);
        if (reward > 0) {
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(maiden);
            if (shop != null) {
                shop.addToBalance(reward);
            }
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_reward", reward), true);
        }
        return true;
    }

    /** 她这次邀请是否还挂着（对方还没接受）。 */
    public static boolean hasPending(ServerPlayer maiden) {
        return PENDING.contains(maiden.getUUID());
    }

    /** 邀请关系是否还存在（对方接受了、或邀请作废时清掉）。 */
    public static boolean isInvited(UUID target) {
        return INVITES.containsKey(target);
    }

    // ==================== 小工具 ====================

    /** 物品栏（含副手）里有没有【命运的指引】。 */
    private static boolean holdsGuidance(ServerPlayer player) {
        return HaiqingTransfer.hasGuidance(player);
    }

    /** 从物品栏（优先主手）消耗一张【命运的指引】。 */
    private static void consumeOneGuidance(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.FATE_GUIDANCE)) {
                stack.shrink(1);
                return;
            }
        }
    }

    /**
     * 清掉背包（{@code getContainerSize()} 覆盖主背包 / 快捷栏 / 盔甲 / 副手）里全部【命运的指引？】。
     * 互换完成后调用，避免残留一张永远用不掉的邀请函。
     */
    private static void clearInviteCards(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean changed = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.FATE_GUIDANCE_INVITE)) {
                stack.setCount(0);
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastChanges();
        }
    }

    private static Component colored(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.BOLD)
                .withStyle(s -> s.withColor(MAIDEN_COLOR));
    }

    /**
     * 邀请目标是否合法：存活、非旁观，且属于<b>杀手阵营</b>——按用户口径含<b>杀手方中立</b>。
     *
     * <p>刻意<b>不用</b> {@code HaiqingSwap.isValidKillerTarget}：那一条走
     * {@code SRERole.isKiller()}（严格杀手：非中立 + 有击杀能力），会把"杀手方中立"挡在外面，
     * 而需求写的是"杀手阵营、杀手中立阵营"。这里统一用宿主的 component 口径
     * {@code SREGameWorldComponent#isKillerTeam}（= {@code canUseKiller() || isNeutralForKiller()}），
     * 与宿主的"同伙可见性/友军击杀"判定一致。</p>
     */
    public static boolean isValidInviteTarget(ServerPlayer target, SREGameWorldComponent game) {
        return target != null
                && game != null
                && GameUtils.isPlayerAliveAndSurvival(target)
                && game.isKillerTeam(target);
    }
}
