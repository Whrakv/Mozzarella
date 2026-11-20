package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;

/**
 * 2.8.21：魔女化·二阶堂希罗（witch_hiro）。
 *
 * <p>不是随机职业：只有「死亡回溯时刻」触发后，由 {@code HiroAscension} 用
 * {@code SREGameWorldComponent#addRole} 把希罗换过去。换职业而不是改单例名字，
 * 这样名字、颜色、直觉、无限体力与结算都天然分离。</p>
 *
 * <p>她死亡、或她亲手击杀的平民数达到开局人数的一半 → 判定"全歼平民"、杀手阵营获胜
 * （见 {@code HiroAscension}）。</p>
 */
public class WitchHiroRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "witch_hiro");

    /** 沿用希罗的职业色。 */
    public static final int COLOR = 0xA01C44;

    public WitchHiroRole() {
        super(
                ID,
                COLOR,
                true,            // 平民阵营（投稿：无小脑惩罚的平民）
                false,           // 无杀手能力（直觉由 setCanUseInstinct 单独开）
                MoodType.REAL,   // 2.8.30：假心情不显示理智，锁 5% 等于没锁；改用真心情，由 HiroAscension 每刻压到 5%
                Integer.MAX_VALUE,
                false);
        // 投稿口径：她是"没有小脑惩罚的平民"——杀人不会触发小脑，别人杀她也不触发
        setCanXiaonao(false);
        setCanBeXiaonao(false);
        setCanUseInstinct(true);   // 魔女透视：默认直觉会把所有存活玩家点亮
        setInstinctNightVision(false);
        setCanSeeCoin(true);
        setOccupiedRoleCount(0);
        // 绝不随机出现：随机池 + 轮选/志愿者列表都要挡
        spawnInfo.maxSpawn = 0;
        spawnInfo.enableChance = 0;
        setHiddenForRoleRotation(true);
    }

    public static boolean isWitch(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }
}
