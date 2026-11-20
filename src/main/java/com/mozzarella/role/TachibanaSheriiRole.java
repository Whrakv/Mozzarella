package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 橘雪莉（tachibana_sherii）——平民阵营，职业色 {@code #8AB4FE}，<b>假心情</b>。
 *
 * <p>【怪力】三种力度共用一条冷却：轻拳（空手左键击退）、重拳（击飞 + 定身）、
 * 全力投掷（抱到头顶 3 秒后向前抛出）。力度用<b>切换键</b>调整（宿主 modeSwitch 机制），
 * 逻辑全在 {@link com.mozzarella.role.sherii.SheriiRuntime}。</p>
 */
public class TachibanaSheriiRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "tachibana_sherii");

    public static final int COLOR = 0x8AB4FE;

    public TachibanaSheriiRole() {
        super(
                ID,
                COLOR,
                true,                                // 平民阵营
                false,                               // 无杀手能力
                MoodType.FAKE,                       // 假心情（投稿：向故障机器人看齐）
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,  // 体力 10 秒
                false);
        setCanSeeCoin(true);
        setInitialCoinCount(0);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    public static boolean isSherii(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isSherii(Player player) {
        if (player == null || player.level() == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isSherii(game.getRole(player));
    }
}
