package com.mozzarella.client;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.network.PigBoConvertedPayload;
import net.minecraft.resources.ResourceLocation;

/** 观察者客户端的转化名单；人物皮肤由各观察者本地绘制。 */
public final class PigBoClientState {
    private static final Set<UUID> CONVERTED = new HashSet<>();
    private static final Set<UUID> KOBE_SKINS = new HashSet<>();
    /** 好人阵营转化的「那个」：击杀时仍吃小脑惩罚，皮肤用 Zuri 和普通转化区分开。 */
    private static final Set<UUID> PENALTY_CONVERTED = new HashSet<>();
    private static final ResourceLocation NOOR =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/noor.png");
    private static final ResourceLocation ZURI =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/zuri.png");
    private static final ResourceLocation KOBE =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/entity/pig_bo/kobe_bryant.png");

    private PigBoClientState() {}

    public static void accept(PigBoConvertedPayload payload) {
        CONVERTED.clear();
        CONVERTED.addAll(payload.players());
        KOBE_SKINS.clear();
        KOBE_SKINS.addAll(payload.kobePlayers());
        PENALTY_CONVERTED.clear();
        PENALTY_CONVERTED.addAll(payload.penaltyPlayers());
    }

    public static boolean isConverted(UUID player) {
        return CONVERTED.contains(player);
    }

    public static boolean hasKobeSkin(UUID player) {
        return KOBE_SKINS.contains(player);
    }

    /** 好人阵营转化来的「那个」（会触发小脑惩罚的那个）。 */
    public static boolean hasPenaltySkin(UUID player) {
        return PENALTY_CONVERTED.contains(player);
    }

    /**
     * 活人和尸体共用同一套皮肤选择；非转化目标交给宿主原皮肤逻辑。
     *
     * <p>好人阵营转化的那个优先用 Zuri——区分优先于科比彩蛋，否则这一档偶发的彩蛋会盖掉辨识度。</p>
     */
    public static ResourceLocation convertedTexture(UUID player) {
        if (player == null || !isConverted(player)) return null;
        if (hasPenaltySkin(player)) return ZURI;
        return hasKobeSkin(player) ? KOBE : NOOR;
    }

    public static void clear() {
        CONVERTED.clear();
        KOBE_SKINS.clear();
        PENALTY_CONVERTED.clear();
    }
}
