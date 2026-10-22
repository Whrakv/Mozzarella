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

import io.wifi.starrailexpress.api.SRERole;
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
 * 【命运的指引】的"邀请函"流程（1.13.2 第二批）。
 *
 * <p>旧行为是「对准杀手长按 6 秒直接互换」，现在拆成<b>两段式</b>：</p>
 * <ol>
 *   <li>命运少女手持【命运的指引】<b>右键</b> → 弹出选择窗口 → 挑一名<b>杀手同伙</b>
 *       （宿主 {@code isKillerTeam}：杀手阵营 + 杀手方中立）→ 确认；</li>
 *   <li>被选中的玩家收到一张【命运的指引？】与 actionbar 提示「命运少女赠予你互换命运的邀请函」，
 *       他<b>手持该邀请函右键</b>即接受：双方互换身份、物品、金币（<b>无视距离</b>），
 *       邀请者获得 {@code haiqingGuidanceSwapReward}（默认 60）金币，【宿命回响】次数 +1；
 *       互换成立后双方背包里的邀请函会被清掉（避免残留一张永远用不掉的）。</li>
 * </ol>
 *
 * <p>几个刻意的决定：</p>
 * <ul>
 *   <li><b>谁被邀请由服务端说了算</b>：界面里的候选名单是服务端算好发下去的（按阵营过滤），
 *       客户端点完只是提议，服务端再校验一次（仍是杀手阵营、仍存活、不是自己）。</li>
 *   <li><b>邀请只在她还拿着【命运的指引】时成立</b>：确认那一刻才消耗手上的那一张，
 *       避免"邀请发出去了、道具却已经不在"。同一名命运少女发新邀请会覆盖旧的。</li>
 *   <li><b>60 金币在互换之后发</b>：互换本身会交换双方余额，先发的话那 60 就会被一起换走。</li>
 *   <li>被邀请者死亡 / 换职 / 离线，或邀请者不再是命运少女 → 邀请作废（邀请函留着也没用，
 *       使用时会给一句提示）。</li>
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
        PayloadTypeRegistry.playS2C().register(OpenHaiqingGuidanceSelectPayload.TYPE,
                OpenHaiqingGuidanceSelectPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HaiqingGuidanceSelectPayload.TYPE,
                HaiqingGuidanceSelectPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HaiqingGuidanceSelectPayload.TYPE,
                (payload, context) -> select(context.player(), payload.target()));
    }

    /** 开局 / 结算：邀请关系清空。 */
    public static void clear() {
        INVITES.clear();
        PENDING.clear();
    }

    // ==================== 第一段：她挑人、发邀请 ====================

    /** 右键【命运的指引】：把候选杀手名单推给客户端开窗口。 */
    public static void openSelect(ServerPlayer maiden) {
        if (!HaiqingTransfer.isMaiden(maiden)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        if (game == null) {
            return;
        }
        List<OpenHaiqingGuidanceSelectPayload.Entry> entries = new ArrayList<>();
        for (ServerPlayer other : maiden.serverLevel().getServer().getPlayerList().getPlayers()) {
            if (other.getUUID().equals(maiden.getUUID())
                    || !isValidInviteTarget(other, game)) {
                continue;
            }
            entries.add(new OpenHaiqingGuidanceSelectPayload.Entry(other.getUUID(),
                    other.getGameProfile().getName()));
        }
        if (entries.isEmpty()) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_no_target"), true);
            return;
        }
        ServerPlayNetworking.send(maiden, new OpenHaiqingGuidanceSelectPayload(entries));
    }

    /** 收到客户端的选择：校验 → 给对方发【命运的指引？】+ actionbar 提示 → 消耗她手上的那一张。 */
    public static void select(ServerPlayer maiden, UUID targetId) {
        if (!HaiqingTransfer.isMaiden(maiden) || targetId == null) {
            return;
        }
        if (!holdsGuidance(maiden)) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_not_held"), true);
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(maiden.level());
        ServerPlayer target = maiden.serverLevel().getServer().getPlayerList().getPlayer(targetId);
        // 服务端二次校验：仍是存活、非自己、且属于杀手阵营（含杀手方中立）
        if (game == null || target == null || target.getUUID().equals(maiden.getUUID())
                || !isValidInviteTarget(target, game)) {
            maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_lost"), true);
            return;
        }

        // 消耗手上的那一张（手上没有就整包找一张，找不到就按上面的提示退出）
        consumeOneGuidance(maiden);

        ItemStack invite = new ItemStack(ModItems.FATE_GUIDANCE_INVITE);
        if (!target.getInventory().add(invite)) {
            target.drop(invite, false);
        }
        INVITES.put(target.getUUID(), maiden.getUUID());
        PENDING.add(maiden.getUUID());

        // 对方：actionbar 提示（原为屏幕中央主标题 + 一条 actionbar 的 guidance_invite_got，内容重复，
        // 现按"主标题一律改快捷栏"的要求合并成这一条）。用 actionbar 而不是聊天栏：被邀请者一定是
        // 杀手阵营玩家，局内存活玩家看不到聊天栏，chat 那条他根本收不到；同文件其它提示也都是 actionbar。
        target.displayClientMessage(Component.translatable("message.mozzarella.haiqing.guidance_invite_title"), true);
        target.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.4F);
        maiden.displayClientMessage(colored("message.mozzarella.haiqing.guidance_invite_sent",
                target.getGameProfile().getName()), true);
    }

    // ==================== 第二段：对方接受、执行互换 ====================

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
