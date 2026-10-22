package com.mozzarella.client;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * 客户端一侧的"翻译键优先"文本（第 179 项的落地实现）。
 *
 * <p>服务端只会给出它自己那门语言的文本（专用服默认 en_us），所以凡是跨网络传过来的
 * 职业名 / 修饰符名 / 物品名，都把翻译键一起带上，这里按键在本机语言里解析；
 * 键不存在（那本来就是一段配置纯文本）才退回服务端给的文本。</p>
 */
public final class ClientText {

    private ClientText() {
    }

    public static Component label(String key, String fallback) {
        if (key != null && !key.isEmpty() && Language.getInstance().has(key)) {
            return Component.translatable(key);
        }
        return Component.literal(fallback == null ? "" : fallback);
    }

    /** 只要字符串的场合（例如 {@code graphics.drawString} 的旧写法）。 */
    public static String plain(String key, String fallback) {
        return label(key, fallback).getString();
    }
}
