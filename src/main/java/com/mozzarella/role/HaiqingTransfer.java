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
import com.mozzarella.network.HaiqingTransferPayload;
import com.mozzarella.network.HaiqingTransferStatePayload;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 【被动·你有我有】（1.13.2 新增）。
 *
 * <p>命运少女开局拿 {@code haiqingStartCoins}（默认 120）金币。宿主完成任务给杀手
 * {@code killerTaskIncome}（默认 5）金币。她可以<b>事先在背包界面里挑好一名玩家</b>
 * （照古怪神探【慷慨解囊】那一套，见 {@code client.HaiqingTransferScreenExtension}）；
 * 此后每完成一个任务，他收到 {@code haiqingTransferCoins}（默认 10）金币；
 * 她本次任务的净收入由 {@code haiqingTransferNetIncome} 决定（默认 0）。</p>
 *
 * <p>累计转账满 {@code haiqingGuidanceFromTransfers}（默认 5）次时，若背包里没有【命运的指引】，
 * 就补发一张——这是它除"【宿命回响】者死亡"之外的唯一来源（商店里已经不再出售）。</p>
 *
 * <p>几条与古怪神探一致的口径：</p>
 * <ul>
 *   <li><b>选中谁由服务端说了算</b>，客户端点头像只是提议，服务端回执到了才改高亮；</li>
 *   <li><b>背包界面只摆杀手阵营玩家的头像</b>：候选名单由服务端随 {@link HaiqingTransferStatePayload}
 *       下发（客户端拿不到阵营映射的全貌），现场再兜一次同样的校验；</li>
 *   <li><b>再点一次同一个人 = 取消选择</b>；</li>
 *   <li><b>余额不足不会扣成负数</b>；余额为 0 且净收入不为正时跳过（目标保留），也不累计次数；</li>
 *   <li><b>只有杀手阵营收得到钱</b>（{@link SREGameWorldComponent#isKillerTeam}，含杀手方中立，
 *       与 {@code HaiqingInvite} 的互换对象同一口径）：选人阶段拒绝并提示，自动转账阶段跳过该笔；</li>
 *   <li>目标死亡/离线 → 自动清空选择并提示。</li>
 * </ul>
 */
public final class HaiqingTransfer {

    /** 命运少女职业色 #A0CBF5。 */
    private static final int MAIDEN_COLOR = 0xA0CBF5;

    /** 命运少女 → 她挑好的转账对象。不在表里 = 还没选，完成任务的转账跳过。 */
    private static final Map<UUID, UUID> TARGETS = new HashMap<>();

    /** 命运少女这一局累计成功转账了多少次（用于补发【命运的指引】）。 */
    private static final Map<UUID, Integer> TRANSFERRED = new HashMap<>();

    /** 宿主结算任务金币前的余额；用于让配置的「净收入」不受任务收入设置影响。 */
    private static final Map<UUID, Integer> QUEST_BALANCE_BEFORE = new HashMap<>();

    /** 本局已发过初始金币的命运少女（中途换职不重复发）。 */
    private static final Set<UUID> START_COINS_GRANTED = new HashSet<>();

    /**
     * 上一份已下发的可转账名单（命运少女 → 名单），只用来判断"要不要补推一份"：
     * 每 20 tick 的兜底轮询拿它跟现算的名单比对，一样就不发包（见 {@link #onServerTick}）。
     */
    private static final Map<UUID, List<UUID>> LAST_ELIGIBLE = new HashMap<>();

    private HaiqingTransfer() {
    }

    /** 在 {@code onInitialize} 里调一次：注册两个包、收包处理与开局/结算钩子。 */
    public static void register() {
        PayloadTypeRegistry.playS2C().register(HaiqingTransferStatePayload.TYPE, HaiqingTransferStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HaiqingTransferPayload.TYPE, HaiqingTransferPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HaiqingTransferPayload.TYPE,
                (payload, context) -> select(context.player(), payload));
        // 每 20 tick 兜一次可转账名单（只在名单真的变了时才发包）
        ServerTickEvents.END_SERVER_TICK.register(HaiqingTransfer::onServerTick);

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(w -> onGameStart(w.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clear());

        // 开局之后才被分配成命运少女的（轮抽模式、中途 /changeRole）也要拿到初始金币——
        // 每局每人只发一次，所以中途换职不会被重置。
        org.agmas.harpymodloader.events.ModdedRoleAssigned.EVENT.register((player, role) -> {
            if (role != null && HaiqingRole.ID.equals(role.identifier()) && player instanceof ServerPlayer sp) {
                grantStartCoins(sp);
                syncState(sp);
            }
        });
    }

    /** 开局 / 结算：这一局的账本清空。 */
    public static void clear() {
        TARGETS.clear();
        TRANSFERRED.clear();
        QUEST_BALANCE_BEFORE.clear();
        START_COINS_GRANTED.clear();
        LAST_ELIGIBLE.clear();
    }

    private static void onGameStart(MinecraftServer server) {
        clear();
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (isMaiden(p)) {
                grantStartCoins(p);
                syncState(p);
            }
        }
    }

    /** 该玩家此刻是不是命运少女。 */
    public static boolean isMaiden(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.getRole(player) != null
                && HaiqingRole.ID.equals(game.getRole(player).identifier());
    }

    /** 宿主任务结算入口调用；职业钩子执行前记录余额。 */
    public static void rememberQuestBalance(Player player) {
        if (player instanceof ServerPlayer sp && isMaiden(sp)) {
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(sp);
            if (shop != null) QUEST_BALANCE_BEFORE.put(sp.getUUID(), shop.balance);
        }
    }

    /** 宿主任务结算出口调用，避免异常跨任务沿用旧余额。 */
    public static void forgetQuestBalance(Player player) {
        if (player != null) QUEST_BALANCE_BEFORE.remove(player.getUUID());
    }

    /**
     * 开局初始金币：只把<b>低于</b>起始值的抬上来（不覆盖她自己攒的钱），且每局每人只发一次。
     */
    private static void grantStartCoins(ServerPlayer maiden) {
        if (!START_COINS_GRANTED.add(maiden.getUUID())) {
            return;
        }
        int start = Math.max(0, MozzarellaConfig.get().haiqingStartCoins);
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(maiden);
        if (shop != null && shop.balance < start) {
            shop.setBalance(start);
        }
    }

    // ==================== 背包界面里挑人 ====================

    private static void select(ServerPlayer player, HaiqingTransferPayload payload) {
        if (!isMaiden(player)) {
            return;
        }
        UUID self = player.getUUID();
        UUID wanted = payload.target();

        if (wanted == null || wanted.equals(self) || wanted.equals(TARGETS.get(self))) {
            TARGETS.remove(self);
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.haiqing.transfer_cleared"), true);
            return;
        }

        ServerPlayer target = player.serverLevel().getServer().getPlayerList().getPlayer(wanted);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.haiqing.transfer_target_gone"), true);
            return;
        }

        // 只有杀手阵营（宿主 isKillerTeam：杀手阵营 + 杀手方中立）才收得到钱——与【命运的指引】
        // 的互换对象同一口径。不合格时保持原选择不动，只提示（界面上的头像只是"可点的提议"）。
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isKillerTeam(target)) {
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.haiqing.transfer_target_gone"), true);
            return;
        }

        TARGETS.put(self, wanted);
        syncState(player);
        player.displayClientMessage(colored("message.mozzarella.haiqing.transfer_picked",
                target.getName().getString(), Math.max(0, MozzarellaConfig.get().haiqingTransferCoins)), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(),
                SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    /**
     * 把"选中谁 + 转账进度 + 可转账名单"推给她自己，背包界面的头像高亮与头像名单全看这一份。
     */
    public static void syncState(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return;
        }
        MozzarellaConfig config = MozzarellaConfig.get();
        List<UUID> eligible = eligibleTargets(player);
        LAST_ELIGIBLE.put(player.getUUID(), eligible);
        ServerPlayNetworking.send(player, new HaiqingTransferStatePayload(
                TARGETS.get(player.getUUID()),
                Math.max(0, config.haiqingTransferCoins),
                TRANSFERRED.getOrDefault(player.getUUID(), 0),
                Math.max(0, config.haiqingGuidanceFromTransfers),
                eligible));
    }

    /**
     * 可转账目标名单：<b>在线的杀手阵营玩家</b>（{@link SREGameWorldComponent#isKillerTeam}，含杀手方中立），
     * 不含她自己。这份名单随状态包下发给客户端，背包界面照着它摆头像——阵营映射只有服务端有全貌。
     *
     * <p>口径必须与 {@link #select} / {@link #payOut} 的校验逐条一致（存活 + 杀手阵营 + 非自己），
     * 否则界面上会出现点了必被拒的头像。</p>
     */
    private static List<UUID> eligibleTargets(ServerPlayer maiden) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        if (game == null || maiden.serverLevel().getServer() == null) {
            return List.of();
        }
        List<UUID> list = new ArrayList<>();
        for (ServerPlayer p : maiden.serverLevel().getServer().getPlayerList().getPlayers()) {
            if (p.getUUID().equals(maiden.getUUID())) {
                continue; // 不能转给自己
            }
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue; // 死人收不到钱；旁观者同样收不到
            }
            if (game.isKillerTeam(p)) {
                list.add(p.getUUID());
            }
        }
        return list;
    }

    /**
     * 每 20 tick 兜一次可转账名单。
     *
     * <p>{@link #syncState} 只在改选、每次转账、开局时推，而名单会随杀手的生死、互换身份、
     * 中途换职变化——不兜这一下，背包界面里的头像可能停在开局那一刻，有人死了还摆着他的头像。
     * 只在名单与上一份不同时才发包（{@link #LAST_ELIGIBLE}），名单稳定时零流量。</p>
     */
    private static void onServerTick(MinecraftServer server) {
        if (server == null || server.getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!isMaiden(p)) {
                continue;
            }
            if (eligibleTargets(p).equals(LAST_ELIGIBLE.get(p.getUUID()))) {
                continue; // 名单没变，不白刷包
            }
            syncState(p);
        }
    }

    // ==================== 完成任务自动转账 ====================

    /**
     * 做完一个任务：按事先挑好的对象自动转一笔，并检查是否该补发【命运的指引】。
     *
     * <p>由 {@link HaiqingRole#onFinishQuest} 调用。宿主先发杀手任务奖励，随后才执行职业钩子；
     * 这里直接转账，不再按平民任务奖励额外扣款。</p>
     *
     * <p>队友收到 {@code haiqingTransferCoins}（默认 10），命运少女本次任务净收入为
     * {@code haiqingTransferNetIncome}（默认 0）。默认任务奖励 +5，因此通常从她余额扣 5，
     * 另外 5 金币由技能产生。余额不会扣成负数。</p>
     */
    public static void payOut(ServerPlayer maiden) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int amount = Math.max(0, config.haiqingTransferCoins);
        if (maiden == null || amount <= 0) {
            return;
        }
        UUID self = maiden.getUUID();
        UUID chosen = TARGETS.get(self);
        if (chosen == null) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.transfer_no_target"), true);
            return;
        }

        ServerPlayer target = maiden.serverLevel().getServer().getPlayerList().getPlayer(chosen);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            TARGETS.remove(self);
            syncState(maiden);
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.transfer_target_gone"), true);
            return;
        }

        // 目标必须仍属于杀手阵营（含杀手方中立），与选人阶段同一个口径做二次兜底——身份可能
        // 在选完之后才变（互换、换职、转中立）。不满足就跳过这一笔：不扣钱、不计次数，并清空选择。
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        if (game == null || !game.isKillerTeam(target)) {
            TARGETS.remove(self);
            syncState(maiden);
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.transfer_target_gone"), true);
            return;
        }

        SREPlayerShopComponent mine = SREPlayerShopComponent.KEY.get(maiden);
        SREPlayerShopComponent theirs = SREPlayerShopComponent.KEY.get(target);
        if (mine == null || theirs == null) {
            return;
        }
        int before = QUEST_BALANCE_BEFORE.getOrDefault(self,
                mine.balance - Math.max(0, SREConfig.instance().killerTaskIncome));
        long desired = (long) before + config.haiqingTransferNetIncome;
        int finalBalance = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, desired));
        if (mine.balance <= 0 && finalBalance <= 0) {
            // 一分钱都没有且配置也不增加收入时，跳过这笔转账。
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.transfer_poor", amount), true);
            return;
        }

        mine.setBalance(finalBalance);
        theirs.addToBalance(amount);

        int total = TRANSFERRED.merge(self, 1, Integer::sum);
        int threshold = Math.max(0, config.haiqingGuidanceFromTransfers);

        maiden.displayClientMessage(colored("message.mozzarella.haiqing.transfer_sent",
                target.getName().getString(), amount, total), true);
        target.displayClientMessage(colored("message.mozzarella.haiqing.transfer_got", amount), true);
        maiden.level().playSound(null, maiden.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.7F, 1.4F);

        if (threshold > 0 && total % threshold == 0) {
            grantGuidance(maiden);
        }
        syncState(maiden);
    }

    /**
     * 补发【命运的指引】：背包里<b>已经有一张就不给</b>（避免越攒越多）。
     * 另一条来源是"【宿命回响】者死亡"，见 {@code HaiqingLuckyPoints}。
     */
    public static void grantGuidance(ServerPlayer maiden) {
        if (hasGuidance(maiden)) {
            return;
        }
        ItemStack card = new ItemStack(ModItems.FATE_GUIDANCE);
        if (!maiden.getInventory().add(card)) {
            maiden.drop(card, false);
        }
        maiden.displayClientMessage(Component.translatable("message.mozzarella.haiqing.guidance_granted")
                .withStyle(ChatFormatting.BOLD)
                .withStyle(s -> s.withColor(MAIDEN_COLOR)), false);
        maiden.level().playSound(null, maiden.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    /** 背包（含副手）里有没有【命运的指引】。 */
    public static boolean hasGuidance(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.FATE_GUIDANCE)) {
                return true;
            }
        }
        return false;
    }

    public static int transferred(UUID maiden) {
        return TRANSFERRED.getOrDefault(maiden, 0);
    }

    private static Component colored(String key, Object... args) {
        return Component.translatable(key, args).withStyle(s -> s.withColor(MAIDEN_COLOR));
    }
}
