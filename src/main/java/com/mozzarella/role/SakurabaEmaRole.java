package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 樱羽艾玛（sakuraba_ema）——<b>平民阵营</b>，职业色 {@code #FE92B4}。
 *
 * <h3>三件套</h3>
 * <ul>
 *   <li><b>被动·自认平凡</b>：开局前 {@code emaRevealSeconds} 秒她（只她自己）看到的身份是「平民」，
 *       到点才恢复为樱羽艾玛并拿到主动技能。见 {@code client.mixin.EmaDisguiseMixin}。</li>
 *   <li><b>被动·挚友继承</b>：二阶堂希罗死亡时，把他尸体里的「希罗的钢笔」转移给存活中的她。</li>
 *   <li><b>主动·体力汲取</b>（三阶段）：阶段①自动随机抽取身边玩家的体力；
 *       阶段②按技能键对准星目标施放缓慢并回复自身；阶段③改名「魔女杀手」、选一名玩家直接击杀。
 *       全部逻辑在 {@link com.mozzarella.role.ema.EmaRuntime}。</li>
 * </ul>
 *
 * <p>按投稿表：真心情、体力同平民、无初始物品/商店、初始金币 0、占用 1、最大刷新 1、
 * 无互斥/绑定、不限定地图、无人数门槛、可被其他职业转变。</p>
 */
public class SakurabaEmaRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sakuraba_ema");

    /** 职业色 {@code #FE92B4}（投稿给定）。 */
    public static final int COLOR = 0xFE92B4;

    public SakurabaEmaRole() {
        super(
                ID,
                COLOR,
                true,                                // 平民阵营
                false,                               // 无杀手能力
                MoodType.REAL,                       // 真心情
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,  // 体力 10 秒
                false);                              // 不可见局内时间
        setCanSeeCoin(true);
        setInitialCoinCount(0);                  // 投稿：初始金币 0
        // 阶段③的击杀不额外给金币（平民击杀本来也不该有杀手奖励）
        setCanEarnKillerCoinAwardsFromKills(false);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    /** 每完成一个任务计数一次（阶段②的解锁条件）。宿主在任务完成时会分发到这里。 */
    @Override
    public void onFinishQuest(Player player, String quest) {
        com.mozzarella.role.ema.EmaRuntime.onQuestFinished(player);
    }

    public static boolean isEma(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isEma(Player player) {
        if (player == null || player.level() == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isEma(game.getRole(player));
    }
}
