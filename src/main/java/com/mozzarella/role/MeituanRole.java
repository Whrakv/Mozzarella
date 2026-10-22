package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 外卖员（meituan）——中立阵营，Mozzarella外卖骑手。
 *
 * <p>四条机制：</p>
 * <ul>
 *   <li><b>职业操守</b>：身上有进行中订单时免疫一切致死（掉出列车与挂机超时除外），击退照常，
 *       无订单时照常可杀（{@link MeituanDelivery} 挂的两个死亡否决事件）。</li>
 *   <li><b>折扣券</b>：其他玩家开局获得「订单机」，可按商店价 {@code meituanDiscountPercent} 折扣
 *       （半价向下取整）下单，外加固定可点的「食物」「饮品」（托盘取货单）。</li>
 *   <li><b>保密发货</b>：下单玩家会被外卖员穿墙透视（未取到货 = 白色轮廓，货已到手 = 职业色轮廓），
 *       右键顾客把货物塞进其快捷栏最左空格，顾客实付的钱此刻入外卖员账。</li>
 *   <li><b>超时</b>：每单死线 = 接单时（进行中订单数 × {@code meituanOrderPerOrderSeconds}
 *       + {@code meituanOrderBaseSeconds}）秒，取货单另加 X×{@code meituanPickupExtraPerOrderSeconds}；
 *       超时每秒共扣 {@code meituanOvertimePenaltyCoins}（多单不叠加），金币清零即死。</li>
 * </ul>
 *
 * <p><b>胜利</b>：跟随「完成交付次数最多」的那名玩家同阵营获胜（死者仍计数；并列则直接胜；
 * 跟随对象是独立中立职业时他赢你就赢——统一走 {@link AllowPlayerWin} 监听器里的
 * {@code SREMurderGameMode.isPlayerTheWinner(top)} 递归判定）。无人下单默认不胜，
 * 配 {@code meituanWinWithNoOrders} 开启后跟随平民阵营获胜。</p>
 *
 * <p>订单账本与全部状态机见 {@link MeituanOrders}，事件接线见 {@link MeituanDelivery}，
 * 设计与裁定见 {@code docs/roles/外卖员.md}。</p>
 */
public class MeituanRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan");

    /** 投稿 #e1e347（浅黄绿）。 */
    public static final int COLOR = 0xE1E347;

    /** 顾客无货时的透视轮廓色：白色。 */
    public static final int NO_GOODS_VISION_COLOR = 0xFFFFFFFF;

    public MeituanRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 非乘客阵营
                false,             // canUseKiller = 无杀手能力
                MoodType.FAKE,     // 假心情
                Integer.MAX_VALUE, // 无限体力
                true
        );
        setNeutrals(true);
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        setCanBeRandomedByOtherRoles(true); // 允许变换（裁定 9）
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
        // Bug 174：不再 setInitialCoinCount(20)——宿主的 ModdedRoleAssigned 监听器会在
        // <b>每次</b>角色落到玩家头上时按 initialCoinCount 无条件 setBalance(20)，
        // 中途 /changeRole / 变换切到外卖员时会把已有金币直接重置成 20。
        // 初始 20 金币改由 MeituanDelivery 挂在 ModdedRoleAssigned 上、只在"开局真正分配"
        // （该玩家本局内没有先被卸过职）时发放，中途换职不动余额。
    }

    /** 开局自带开锁器 + 【接单机】（第 136 项：接单机开局自带一把）。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(TMMItems.LOCKPICK.getDefaultInstance(),
                ModItems.ORDER_ACCEPTOR.getDefaultInstance());
    }

    /**
     * Bug 修复 16：外卖员的任务完成金币奖励归 0——宿主按"中立完成任务"给
     * {@code civilianTaskReward}（含连击加成），外卖员靠配送赚钱，做任务不应有收入。
     * 宿主先发奖再回调本方法，这里把基础奖励扣回（连击加成部分随之作废）。
     */
    @Override
    public void onFinishQuest(Player player, String quest) {
        // 同命运少女：扣回任务奖励时必须"最多扣到 0"，否则余额会被扣成负数
        // （金币显示错乱、之后所有扣款因"余额不足"而失效）。见 com.mozzarella.util.Coins。
        com.mozzarella.util.Coins.deductUpTo(player,
                io.wifi.starrailexpress.SREConfig.instance().civilianTaskReward);
    }

    /** 商店：只有「外卖摩托」与【接单机】（第 136 项：商店也出售一份备用的接单机）。 */
    @Override
    public List<ShopEntry> getShopEntries() {
        java.util.List<ShopEntry> entries = new java.util.ArrayList<>(2);
        entries.add(new ShopEntry(ModItems.MOTORCYCLE.getDefaultInstance(),
                MozzarellaConfig.get().meituanMotorcyclePrice, ShopEntry.Type.TOOL));
        int acceptorPrice = MozzarellaConfig.get().meituanOrderAcceptorPrice;
        if (acceptorPrice > 0) {
            entries.add(new ShopEntry(ModItems.ORDER_ACCEPTOR.getDefaultInstance(),
                    acceptorPrice, ShopEntry.Type.TOOL));
        }
        return entries;
    }

    // ==================== 便捷判定 ====================

    public static boolean isMeituan(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isMeituan(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isMeituan(game.getRole(player));
    }
}
