package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.CustomWinnerRole;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.GameUtils.WinStatus;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 泽渡可可（coco）——中立阵营的孤独实况博主。投稿：典狱长&可可。
 *
 * <p>两条互相拉扯的被动逼着她保持"不远不近"的社交距离：</p>
 * <ul>
 *   <li><b>嘴臭</b>：和人相处满 60 秒就忍不住骂人，san 掉落加快 50%；</li>
 *   <li><b>捉迷藏创伤综合征</b>：独处超过 30 秒，san 掉落加快到 1.5 倍。
 *       san 一旦见底，立刻【魔女化】。</li>
 * </ul>
 *
 * <p><b>魔女化</b>：全场头顶出现倒计时，她指甲变长——左键击退 II、同一目标三下致死，
 * 自带一格盾且碎盾 30 秒后未死则恢复。限时内杀光所有人则获胜；超时或中途死亡则失败。</p>
 *
 * <p><b>胜利条件</b>：未魔女化时活到最后即获胜，且不影响其他阵营的胜负；魔女化后必须杀光全场。</p>
 *
 * <p>状态机与被动实现见 {@link CocoLogic}。千里眼魔法（注视者面板）见客户端
 * {@code CocoGazeHud}。</p>
 *
 * <p><b>时间回溯</b>：魔女化期间她一死，全场就拨回魔女化开始的那一刻，只有她回不来
 * （见 {@link CocoRewind}）。投稿原案里回溯的触发条件是"局内有月代雪 / 二阶堂希罗"，
 * 这两个职业至今不存在，于是改由她自己的死亡触发——效果与原案的月代雪分支一致：
 * 回溯至魔女化前，泽渡可可死亡。</p>
 */
public class CocoRole extends CustomWinnerRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "coco");

    /** 可可色 rgb(255, 104, 31)。 */
    public static final int COLOR = 0xFF681F;

    public CocoRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 非好人阵营
                false,             // canUseKiller = 无杀手能力（魔女化后靠指甲，不走杀手那套）
                MoodType.REAL,     // 真心情：san 会掉，掉空即魔女化，是她的核心驱动
                Integer.MAX_VALUE, // 表格"体力 0 = 无限"，宿主里 0 反而是跑不动，无限须传 MAX_VALUE
                true               // 可见局内时间
        );
        setNeutrals(true);
        setCanSeeCoin(true);
        // 投稿表 Q 列填"启用"，即允许其他职业变换为可可，保持宿主默认不动。
        // 人数门槛 8 人（投稿表 U 列）。
        spawnInfo.minEnabledPlayer = MozzarellaConfig.get().cocoMinPlayers;
        spawnInfo.maxSpawn = 1;
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        return List.of(new ShopEntry(ModItems.COCO_PHOTO.getDefaultInstance(),
                MozzarellaConfig.get().cocoPhotoPrice, ShopEntry.Type.TOOL));
    }

    /**
     * 胜利判定。宿主只对<b>存活</b>玩家调用本方法，所以能进来就说明可可还活着。
     *
     * <ul>
     *   <li>魔女化中：场上除她之外还有活人 → 压住结算（{@link WinStatus#NONE}），
     *       让她有机会杀完；杀光了 → {@link WinStatus#CUSTOM}，她独赢。</li>
     *   <li>未魔女化：不干预（{@link WinStatus#NOT_MODIFY}），随大局走。她只要活到最后就算赢，
     *       这一条在 {@link #didPlayerWin} 里表达，不抢其他阵营的胜负。</li>
     * </ul>
     */
    @Override
    public WinStatus checkWin(ServerPlayer player, WinStatus winStatus) {
        if (!CocoLogic.isWitch(player)) {
            return WinStatus.NOT_MODIFY;
        }
        if (CocoLogic.hasOtherAlivePlayer(player)) {
            // 倒计时还没走完就先别结算；超时由 CocoLogic 直接杀死她，届时她不再存活，本方法也不会被调用。
            return WinStatus.NONE;
        }
        return WinStatus.CUSTOM;
    }

    /**
     * 未魔女化时"活到最后"即获胜，且不改变其他阵营的胜负（宿主按 original 正常结算他们）。
     * 魔女化则只认杀光全场——那条路走通时 {@link #checkWin} 已经返回 CUSTOM。
     */
    @Override
    public boolean didPlayerWin(ServerPlayer player, boolean original, WinStatus winStatus) {
        if (winStatus == WinStatus.NONE) {
            return original;
        }
        if (CocoLogic.isWitch(player)) {
            return !CocoLogic.hasOtherAlivePlayer(player);
        }
        return GameUtils.isPlayerAliveAndSurvival(player);
    }

    /** 开局自带一张自拍照，方便她立刻开始"营业"。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(ModItems.COCO_PHOTO.getDefaultInstance());
    }
}
