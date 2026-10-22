package com.mozzarella.client;

import java.util.List;

import net.minecraft.core.BlockPos;

/**
 * 本局画板坐标的客户端账本（第 210 项）：服务端开局扫一次、发一份
 * （{@code PaintingEaselPayload}），玩家接任务时还会补发一次。
 *
 * <p>只影响画面：真正"什么时候画"的门控在 {@link PaintingHighlightRenderer} 里
 * （开着任务透视 + 手上有绘画任务）。</p>
 */
public final class PaintingEaselClientState {

    private static List<BlockPos> easels = List.of();

    private PaintingEaselClientState() {
    }

    public static void accept(List<BlockPos> positions) {
        easels = List.copyOf(positions);
    }

    public static List<BlockPos> easels() {
        return easels;
    }

    /** 跨局清理（换图 / 断线时调用，见 {@code MozzarellaClient} 的清理钩子）。 */
    public static void reset() {
        easels = List.of();
    }
}
