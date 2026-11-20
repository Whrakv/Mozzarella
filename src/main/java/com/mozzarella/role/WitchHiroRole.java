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
                false,           // 不再是平民
                true,            // 有杀手能力（会她的直觉也靠它）
                MoodType.FAKE,   // 理智锁定由 HiroAscension 每刻压
                Integer.MAX_VALUE,
                false);
        setCanUseInstinct(true);   // 魔女透视：默认直觉会把所有存活玩家点亮
        setInstinctNightVision(false);
        setCanSeeCoin(true);
        setOccupiedRoleCount(0);
        // 绝不随机出现
        spawnInfo.maxSpawn = 0;
        spawnInfo.enableChance = 0;
    }

    public static boolean isWitch(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }
}
