package com.mozzarella.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * 让"交给客户端显示的文本"保持可翻译（第 179 项那类 bug 的公共出口）。
 *
 * <p>根因：宿主的职业名、修饰符名、物品名都是 {@code Component.translatable(...)}，
 * 在<b>服务端</b>调 {@code getString()} 只会得到服务端语言（专用服默认 en_us）的文本，
 * 中文玩家的界面就冒英文。做法是把**翻译键**与**服务端文本兜底**一起带给客户端，
 * 客户端用 {@code Language.has(key)} 判断后自己按本机语言解析（见 {@code ClientText}）。</p>
 */
public final class DisplayText {

    private DisplayText() {
    }

    /**
     * 组件自己的翻译键（{@link #keyOf(Component)}）；不是可翻译组件、或带参数的一律返回空串。
     *
     * <p>带参数（{@code %s}）的不收：那种情况下客户端只拿键拼不出参数，不如用服务端文本兜底。</p>
     */
    public static String keyOf(Component component) {
        if (component != null
                && component.getContents() instanceof TranslatableContents translatable
                && translatable.getArgs().length == 0) {
            return translatable.getKey();
        }
        return "";
    }

    /** 服务端解析出来的兜底文本（客户端解析不出键时用它）。 */
    public static String fallbackOf(Component component) {
        return component == null ? "" : component.getString();
    }

    /** 常见用法的合体：给一个组件，返回 {@code [翻译键, 兜底文本]}。 */
    public static String[] pair(Component component) {
        return new String[] { keyOf(component), fallbackOf(component) };
    }
}
