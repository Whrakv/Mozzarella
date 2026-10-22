package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.FannyDonatePayload;
import com.mozzarella.network.FannyDonateStatePayload;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * 古怪神探的【慷慨解囊】——转账攒觉醒。
 *
 * <p>古怪神探<b>事先在背包界面里挑好收款人</b>（那一排头像，照宿主巫毒师的路子做，
 * 见 {@code client.FannyRoleScreenExtension}）。此后每做完一个任务，
 * {@code fannyDonatePerTask} 块钱<b>自动</b>从自己兜里转给他，不再打断手上的事。
 * 累计转出满 {@code fannyAwakenThreshold} 块，【麻烦制造者】<b>觉醒</b>——
 * 从"随机抽一个"变成"两个事件里挑一个"。</p>
 *
 * <p>1.11.7.0 之前是"每做完一个任务弹一次选人窗口"。用户要求改成事先选定：
 * 做任务的当口正是最忙的时候，弹窗打断人；而且收款人本来就该是一个<b>稳定的策略选择</b>，
 * 不是每次重新决定的事。</p>
 *
 * <p>几条刻意的决定：</p>
 * <ul>
 *   <li><b>选中谁由服务端说了算。</b>客户端点头像只是提议，服务端校验完回一份
 *       {@link FannyDonateStatePayload}，客户端照着改高亮。</li>
 *   <li><b>再点一次同一个人 = 取消选择</b>（收款人置空，做任务就不再转账）。</li>
 *   <li><b>钱是自己的。</b>余额不够就这一笔跳过，收款人保持不变，下个任务接着转。
 *       平民做完一个任务进账 {@code civilianTaskReward}（宿主默认 50），
 *       所以默认转 5 块相当于抽一成税。</li>
 *   <li><b>收款人默认看不到是谁转的</b>（只有一条"有人转了你 N 金币"的提示），
 *       免得这个机制变成"古怪神探自曝身份"的开关。想反过来玩就开
 *       {@code fannyDonateRevealSender}。</li>
 * </ul>
 */
public final class FannyDonation {

    /** 古怪神探职业色 RGB(255,255,153)。 */
    private static final int FANNY_COLOR = 0xFFFF99;

    /** 古怪神探 → 他挑好的收款人。不在表里 = 还没选，做任务也就不转账。 */
    private static final Map<UUID, UUID> TARGETS = new HashMap<>();

    /** 每个古怪神探这一局累计转出去多少钱。 */
    private static final Map<UUID, Integer> DONATED = new HashMap<>();

    private FannyDonation() {
    }

    /** 在 {@code onInitialize} 里调一次：注册两个包与收包处理。 */
    public static void register() {
        PayloadTypeRegistry.playS2C().register(FannyDonateStatePayload.TYPE, FannyDonateStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(FannyDonatePayload.TYPE, FannyDonatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FannyDonatePayload.TYPE,
                (payload, context) -> select(context.player(), payload));
    }

    /** 开局 / 结算都要清空——这两个数只在一局之内有意义。 */
    public static void clear() {
        TARGETS.clear();
        DONATED.clear();
    }

    public static int donated(UUID uuid) {
        return DONATED.getOrDefault(uuid, 0);
    }

    /** 累计转出是否够门槛。门槛配 0 = 一开局就是觉醒态。 */
    public static boolean isAwakened(UUID uuid) {
        return donated(uuid) >= Math.max(0, MozzarellaConfig.get().fannyAwakenThreshold);
    }

    public static boolean isAwakened(ServerPlayer player) {
        return player != null && isAwakened(player.getUUID());
    }

    // ==================== 挑收款人 ====================

    /**
     * 收到背包界面里那一下点击：校验身份与目标，然后记下来并回执。
     *
     * <p>点已经选中的那个人 = 取消选择；{@code payload.target()} 为 null 同样是取消。</p>
     */
    private static void select(ServerPlayer player, FannyDonatePayload payload) {
        if (!FannyRole.isFanny(player)) {
            return;
        }
        UUID self = player.getUUID();
        UUID wanted = payload.target();

        if (wanted == null || wanted.equals(self) || wanted.equals(TARGETS.get(self))) {
            TARGETS.remove(self);
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.fanny.donate_cleared"), true);
            return;
        }

        ServerPlayer target = player.serverLevel().getServer().getPlayerList().getPlayer(wanted);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.fanny.donate_target_gone"), true);
            return;
        }

        TARGETS.put(self, wanted);
        syncState(player);
        player.displayClientMessage(colored("message.mozzarella.fanny.donate_picked",
                target.getName().getString(), Math.max(0, MozzarellaConfig.get().fannyDonatePerTask)), true);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    /** 把"选中谁 + 觉醒进度"推给他自己。背包界面的头像高亮全看这一份。 */
    public static void syncState(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return;
        }
        MozzarellaConfig config = MozzarellaConfig.get();
        ServerPlayNetworking.send(player, new FannyDonateStatePayload(
                TARGETS.get(player.getUUID()),
                Math.max(0, config.fannyDonatePerTask),
                donated(player.getUUID()),
                Math.max(0, config.fannyAwakenThreshold)));
    }

    // ==================== 做完任务自动转账 ====================

    /**
     * 做完一个任务：按事先挑好的收款人自动转一笔。
     *
     * <p>由 {@link FannyRole#onFinishQuest} 调用——那个钩子在宿主发完任务奖励金币<b>之后</b>才跑，
     * 所以这会儿他兜里的钱是够转的。</p>
     */
    public static void payOut(ServerPlayer player) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int amount = Math.max(0, config.fannyDonatePerTask);
        if (player == null || amount <= 0) {
            return;
        }
        UUID self = player.getUUID();
        UUID chosen = TARGETS.get(self);
        if (chosen == null) {
            // 还没挑人：提醒一句上哪儿挑，别让他以为这个机制坏了。
            player.displayClientMessage(colored("message.mozzarella.fanny.donate_no_target"), true);
            return;
        }

        ServerPlayer target = player.serverLevel().getServer().getPlayerList().getPlayer(chosen);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            TARGETS.remove(self);
            syncState(player);
            player.displayClientMessage(colored("message.mozzarella.fanny.donate_target_gone"), true);
            return;
        }

        SREPlayerShopComponent mine = SREPlayerShopComponent.KEY.get(player);
        SREPlayerShopComponent theirs = SREPlayerShopComponent.KEY.get(target);
        if (mine == null || theirs == null) {
            return;
        }
        if (mine.balance < amount) {
            // 钱不够：这一笔跳过，收款人留着，下个任务接着转。
            player.displayClientMessage(colored("message.mozzarella.fanny.donate_poor", amount), true);
            return;
        }

        mine.addToBalance(-amount);
        theirs.addToBalance(amount);

        boolean wasAwakened = isAwakened(self);
        int total = DONATED.merge(self, amount, Integer::sum);
        int threshold = Math.max(0, config.fannyAwakenThreshold);

        player.displayClientMessage(colored("message.mozzarella.fanny.donate_sent",
                target.getName().getString(), amount, Math.min(total, threshold), threshold), true);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.4F);

        if (config.fannyDonateRevealSender) {
            target.displayClientMessage(colored("message.mozzarella.fanny.donate_got_named",
                    player.getName().getString(), amount), true);
        } else {
            target.displayClientMessage(colored("message.mozzarella.fanny.donate_got", amount), true);
        }

        if (!wasAwakened && isAwakened(self)) {
            announceAwakened(player);
        }
        syncState(player);
    }

    /** 觉醒：只有他自己知道。 */
    private static void announceAwakened(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.mozzarella.fanny.awakened")
                .withStyle(ChatFormatting.BOLD)
                .withStyle(s -> s.withColor(FANNY_COLOR)), true);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private static Component colored(String key, Object... args) {
        return Component.translatable(key, args).withStyle(s -> s.withColor(FANNY_COLOR));
    }
}
