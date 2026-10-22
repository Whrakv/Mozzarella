package com.mozzarella.client;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.CooldownQueryDuck;

import io.wifi.starrailexpress.content.item.SniperRifleItem;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 狙击枪诊断（用户 2026/10/3：「秒狙我实在有点分不清到底是我操作没出来还是有问题」）。
 *
 * <p>把"每一次左键开火尝试"的判定当场摊开：鼠标回调那一刻手上的东西、槽位、狙击枪冷却还剩多少、
 * 膛里几发弹、按没按着 Shift，以及这一枪最后<b>到底有没有发出去</b>。结果给两条出口：</p>
 * <ul>
 *   <li><b>快捷栏标题</b>：「已打出」／「没打出来：原因」——玩家不用读日志就能自己判断；</li>
 *   <li><b>日志</b>：{@code [SniperDiag]} 行，由 {@code tools/sniper_diag_report.py} 汇总
 *       （服务端也会写 {@code SRV ...} 行）。</li>
 * </ul>
 *
 * <h3>日志行（报告脚本认的就是这几种）</h3>
 * <pre>{@code
 * CLICK #3 slot=2 t=1234 hand=... cooldownTicks=0 ammo=2 sneak=false verdict=TRY_FIRE
 * SENT  #3 action=SHOOT target=-1 block=...
 * RESULT #3 FIRED t=1234            /  RESULT #3 DROPPED t=1234 reason=...
 * SLOT  2 -> 1 t=1230              （槽位变了——滚轮与数字键都看得见）
 * KEY   slot=2 t=1230 (was 1)      （数字键按下、当场生效那一刻，只有真按数字键才有）
 * }</pre>
 *
 * <p>{@code t} 是客户端 {@code Level#getGameTime()}（刻），也就是报告脚本用来判"按键与点击差几刻"的口径：
 * 同一刻或差一刻的"点击早于切栏"就是当年那个竞态窗口（beta.6 已修），差好几刻就是玩家自己点早了。</p>
 *
 * <p>诊断为什么值得存在：狙击枪的开火被宿主写在 {@code MouseHandler#onPress} 的 HEAD 上（原始 GLFW
 * 鼠标回调），它第一句就是"手上不是狙击枪就 return"，<b>静默</b>；而数字键切快捷栏的槽位写入
 * 原本要等下一刻的 {@code Minecraft#tick}（见 {@link com.mozzarella.client.mixin.InstantHotbarSelectMixin}）。
 * 于是"切枪太早点左键"和"真的出 bug 了"在体感上完全一样。</p>
 */
public final class SniperDiag {

    /** 点完等几刻再结算（发包是同步的，留一点余量）。 */
    private static final int SETTLE_TICKS = 2;

    private static int seq;
    private static int pendingTicks;
    private static String pendingReason;
    private static boolean pending;
    private static boolean sentThisAttempt;
    /** 这一次待结算的点击里，若发出去的不是开火（装/卸倍镜、装弹），记下它。 */
    private static String pendingOtherAction;
    /** 上一次看到的快捷栏槽位（-1 = 还没记录过）。 */
    private static int lastSlot = -1;

    private SniperDiag() {
    }

    public static boolean enabled() {
        return MozzarellaConfig.get().sniperDiagnostics;
    }

    /** 左键按下（没有界面）时调用：把这一刻的状态记下来。 */
    public static void onClick(Minecraft mc) {
        if (!enabled() || mc == null || mc.player == null || mc.screen != null) {
            return;
        }
        LocalPlayer player = mc.player;
        ItemStack hand = player.getMainHandItem();
        int slot = player.getInventory().selected;
        int tick = tick(player);
        boolean sneak = player.isShiftKeyDown();
        int cooldown = ((CooldownQueryDuck) player.getCooldowns())
                .mozzarella$remainingTicks(TMMItems.SNIPER_RIFLE);
        int ammo = SniperRifleItem.getAmmoCount(hand);

        String reason = null;
        if (player.isSpectator()) {
            reason = "旁观者";
        } else if (!hand.is(TMMItems.SNIPER_RIFLE)) {
            reason = "手上不是狙击枪（槽位 " + (slot + 1) + " 拿的是「"
                    + hand.getHoverName().getString() + "」）";
        } else if (cooldown > 0) {
            reason = "狙击枪还在冷却（剩 " + trim(cooldown) + " 秒）";
        } else if (ammo <= 0) {
            reason = "膛里没有子弹";
        } else if (sneak) {
            // 宿主：Shift+左键走"装/卸倍镜"那条分支，本来就不会开火（没有倍镜在包里时什么都不发）
            reason = "按着 Shift（Shift+左键是装/卸倍镜，不是开火）";
        }

        pending = true;
        pendingTicks = SETTLE_TICKS;
        pendingReason = reason;
        pendingOtherAction = null;
        sentThisAttempt = false;
        seq++;

        MozzarellaMod.LOGGER.info(
                "[SniperDiag] CLICK #{} slot={} t={} hand={} cooldownTicks={} ammo={} sneak={} verdict={}",
                seq, slot + 1, tick, hand.getItem(), cooldown, ammo, sneak,
                reason == null ? "TRY_FIRE" : reason);
    }

    /** 客户端真的把狙击枪的包发出去了（{@code SniperSlotSyncMixin} 里调）。 */
    public static void onPayload(SniperShootPayload payload) {
        if (!enabled()) {
            return;
        }
        if (payload.action() == SniperShootPayload.Action.SHOOT) {
            sentThisAttempt = true;
        } else if (pending) {
            pendingOtherAction = payload.action().name();
        }
        // 只有"刚点完这一次"的包才带点击编号；几秒后自己按 R 装弹那种不带编号（#-1），
        // 否则报告脚本会把那次装弹误当成某次点击的结果（编号会被重复使用）。
        MozzarellaMod.LOGGER.info("[SniperDiag] SENT #{} action={} target={} block={}",
                pending ? seq : -1, payload.action(), payload.targetOrShooterId(), payload.hitBlockPos());
    }

    /** END_CLIENT_TICK：观察换栏，并结算上一次点击。 */
    public static void tick(Minecraft mc) {
        if (!enabled() || mc == null || mc.player == null) {
            return;
        }
        // 换栏观测：滚轮与数字键都从这里看得见（配合 CLICK 行的 t= 就能算出"差几刻"）
        int slot = mc.player.getInventory().selected;
        if (lastSlot >= 0 && slot != lastSlot) {
            MozzarellaMod.LOGGER.info("[SniperDiag] SLOT {} -> {} t={}",
                    lastSlot + 1, slot + 1, tick(mc.player));
        }
        lastSlot = slot;

        if (!pending || --pendingTicks > 0) {
            return;
        }
        pending = false;
        int tick = tick(mc.player);
        if (sentThisAttempt) {
            report(mc.player, "已打出这一枪", ChatFormatting.GREEN);
            MozzarellaMod.LOGGER.info("[SniperDiag] RESULT #{} FIRED t={}", seq, tick);
            return;
        }
        if (pendingOtherAction != null) {
            // 这一次点成了别的狙击枪动作（装/卸倍镜），本来就不是开火，不算异常
            report(mc.player, "这一次点成了「" + actionName(pendingOtherAction) + "」（不是开火）",
                    ChatFormatting.YELLOW);
            MozzarellaMod.LOGGER.info("[SniperDiag] RESULT #{} OTHER action={} t={}",
                    seq, pendingOtherAction, tick);
            return;
        }
        String text = pendingReason != null
                ? "没打出来：" + pendingReason
                : "没打出来：客户端放行了却没发包（这是异常，请把日志发给作者）";
        report(mc.player, text, ChatFormatting.RED);
        MozzarellaMod.LOGGER.info("[SniperDiag] RESULT #{} DROPPED t={} reason={}", seq, tick,
                pendingReason != null ? pendingReason : "PASSED_GATE_BUT_NO_PACKET");
    }

    private static String actionName(String action) {
        return switch (action) {
            case "RELOAD" -> "装弹";
            case "INSTALL_SCOPE" -> "装倍镜";
            case "UNINSTALL_SCOPE" -> "卸倍镜";
            default -> action;
        };
    }

    private static int tick(LocalPlayer player) {
        return player.level() == null ? -1 : (int) player.level().getGameTime();
    }

    private static void report(LocalPlayer player, String text, ChatFormatting color) {
        player.displayClientMessage(
                Component.literal("[狙击诊断] " + text).withStyle(color), true);
    }

    /** 冷却 tick → 秒（一位小数，整数不留 .0）。 */
    private static String trim(int ticks) {
        double seconds = ticks / 20.0;
        String text = String.format(java.util.Locale.ROOT, "%.1f", seconds);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
