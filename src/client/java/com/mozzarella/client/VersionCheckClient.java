package com.mozzarella.client;

import com.mozzarella.VersionCheck;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/**
 * 收到服务端报来的版本号，和自己这一份比一比。
 *
 * <p>一致就<b>什么也不做</b>——绝大多数时候都是一致的，不该有任何打扰。
 * 不一致才提醒，而且走两条道一起上：</p>
 * <ul>
 *   <li><b>Toast</b>（右上角弹窗）：进服那会儿屏幕上东西多，actionbar 一闪就没；
 *       toast 独立于游戏 HUD，还能自定义停留时长（这里给 15 秒）。</li>
 *   <li><b>聊天栏</b>：留一条能往回翻的记录，方便截图报问题。</li>
 * </ul>
 */
public final class VersionCheckClient {

    /** 自定义一个 toast 类型，只为把停留时间从默认的 5 秒拉到 15 秒。 */
    private static final SystemToast.SystemToastId TOAST_ID =
            new SystemToast.SystemToastId(15_000L);

    private VersionCheckClient() {
    }

    public static void accept(String serverVersion) {
        String mine = VersionCheck.VERSION;
        if (mine.equals(serverVersion)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.getToasts().addToast(SystemToast.multiline(mc, TOAST_ID,
                Component.translatable("toast.mozzarella.version.title"),
                Component.translatable("toast.mozzarella.version.desc", mine, serverVersion)));
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable("message.mozzarella.version.mismatch", mine, serverVersion)
                            .withStyle(ChatFormatting.RED), false);
        }
    }
}
