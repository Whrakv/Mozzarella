package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 伪造家（faker）——杀手阵营的赝品匠人。投稿：职业设计表第 36 行。
 *
 * <p>目标是"有时候，请别太相信你的眼睛"。三件赝品各骗一种感官：</p>
 * <ul>
 *   <li><b>假玩家</b>（主动技能）：先在原地埋一个只有自己看得见的标记，再按一次让标记处
 *       长出一个顶着<b>随机存活玩家</b>皮肤和名字的假人。它随机游荡 15 秒，谁动手打它，
 *       它就戴上嗤笑面具，并把动手的人视野拉近、锁死在它脸上 1.5 秒——
 *       但这一刀<b>不算任何击杀</b>，见 {@link FakerDummyEntity}。</li>
 *   <li><b>伪造枪</b>：只有枪声，没有子弹；开火后 3 秒内别人眼里他一直举着左轮，
 *       实际手上是什么就用什么（所以此时捅刀照样有刀声）。见 {@code FakeGunItem}。</li>
 *   <li><b>伪造食物</b>：把别人背包里的吃食换成一模一样的赝品，咬下去只有嗤笑、眼前一黑，
 *       外加心情掉一大截。便宜（10）但有购买冷却，走的是宿主商店自带的那套物品冷却。
 *       见 {@code FakeFoodItem}。</li>
 * </ul>
 *
 * <p>开局白送一个一次性的<b>欺诈</b>：和场上的假玩家换位置、换皮肤。见 {@code DeceptionItem}。</p>
 *
 * <p>商店是<b>整份覆盖</b>默认杀手商店的（投稿表 L 列只列了 6 项），
 * 所以伪造家没有手榴弹 / 短管霰弹枪 / 疯狂模式 / 鞭炮 / 撬棍 / 裹尸袋 / 便签。
 * 完整设计与裁定见 {@code docs/roles/伪造家.md}。</p>
 */
public class FakerRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker");

    /** 投稿表 C 列：#808080 灰。 */
    public static final int COLOR = 0x808080;

    public FakerRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 杀手阵营
                true,              // canUseKiller = 自带杀手商店/直觉/无法拾取左轮
                MoodType.FAKE,     // 假心情（投稿表 H 列，也是杀手默认）
                Integer.MAX_VALUE, // 体力未填 → 杀手默认无限；宿主里 0 反而是跑不动，无限须传 MAX_VALUE
                true               // 隐藏计分板（与杀手一致）
        );
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        setCanUseInstinct(true);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    /**
     * 商店（投稿表 L 列）：刀、伪造枪、伪造食物、左轮手枪、开锁器、停电。
     * 注意左轮标价 400，比杀手默认的 285 贵——投稿有意为之。
     *
     * <p>无玩家上下文（宿主价格快照表拍 player=null 等）：按"最近产生特惠的伪造家"
     * 定价（Bug 141 的快照重建沿用；Bug 189 起购买/显示改走带玩家的
     * {@link #getShopEntries(Player)}，不会让别的伪造家共享这份 0 价）。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        return buildShopEntries(FakerKillState.currentFaker());
    }

    /**
     * Bug 189：按<b>浏览/购买者本人</b>定价与扣次——只有他自己有免费次数才显示 0 且购买免费，
     * 其它伪造家看到原价、按原价扣钱，堵死"某伪造家有次数、其它伪造家无限白嫖"的漏洞。
     * 客户端 UI 本地重算与服务端购买（{@code ShopContent#getShopEntries(SRERole, Player)} →
     * {@code SRERole#getShopEntries(Player)}）都走这个带玩家入口。
     *
     * <p>Bug 195（189 的显示回归修复）：<b>null 玩家</b>（宿主 {@code ShopPriceTable.build()}
     * 拍价格快照表时按 {@code getShopEntries((Player)null)} 走这里）不能按"没有买家"处理——
     * 那样快照永远是原价，客户端 UI 的 {@code overrideBasePrice} 会把"本人有次数"的本地重算价
     * 强制覆盖回原价（141 修复复发）。null 时回退到与 no-arg 相同的
     * {@link FakerKillState#currentFaker()} 语义（141 时代的快照行为：有次数的伪造家即 0），
     * 真实买家（UI/购买）仍按本人 UUID 定价，189 的防白嫖不受影响。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries(net.minecraft.world.entity.player.Player player) {
        return buildShopEntries(player == null ? FakerKillState.currentFaker() : player.getUUID());
    }

    private List<ShopEntry> buildShopEntries(java.util.UUID buyer) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(new ShopEntry(TMMItems.KNIFE.getDefaultInstance(), cfg.fakerKnifePrice,
                ShopEntry.Type.WEAPON));
        // 【伪造枪】Bug 修复 44：击杀后免费 1 次（价格显示 0），买完恢复原价
        int gunPrice = FakerKillState.freeGunCharges(buyer) > 0 ? 0 : cfg.fakerGunPrice;
        entries.add(new ShopEntry(new ItemStack(ModItems.FAKE_GUN), gunPrice,
                ShopEntry.Type.WEAPON) {
            @Override
            public boolean onBuy(Player player) {
                if (!org.agmas.noellesroles.utils.RoleUtils.insertStackInFreeSlot(player, stack().copy())) {
                    return false;
                }
                FakerKillState.consumeFreeGun(
                        player instanceof net.minecraft.server.level.ServerPlayer sp
                                ? sp.serverLevel().getServer() : null,
                        player.getUUID());
                return true;
            }
        });
        // 【伪造食物】Bug 修复 47：免费次数可叠加，免费时价格显示 0
        // Bug 修复 142：购买本身不再进冷却（可连续买入/免费领），冷却挪到使用后
        // （FakeFoodItem#interactLivingEntity 掉包成功时触发 fakerFoodUseCooldownSeconds）。
        int foodCharges = FakerKillState.freeFoodCharges(buyer);
        ItemStack foodIcon = new ItemStack(ModItems.FAKE_FOOD);
        entries.add(new ShopEntry(foodIcon, foodCharges > 0 ? 0 : cfg.fakerFoodPrice,
                ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(Player player) {
                if (!org.agmas.noellesroles.utils.RoleUtils.insertStackInFreeSlot(player, stack().copy())) {
                    return false;
                }
                FakerKillState.consumeFreeFood(
                        player instanceof net.minecraft.server.level.ServerPlayer sp
                                ? sp.serverLevel().getServer() : null,
                        player.getUUID());
                return true;
            }
        });
        entries.add(new ShopEntry(TMMItems.REVOLVER.getDefaultInstance(), cfg.fakerRevolverPrice,
                ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), cfg.fakerLockpickPrice,
                ShopEntry.Type.TOOL));
        entries.add(ModShopEntries.blackout(cfg.fakerBlackoutPrice));
        return entries;
    }

    /** 开局自带一个【欺诈】——商店不卖，所以一局只能用这一次。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(new ItemStack(ModItems.DECEPTION));
    }

    // ==================== 身份判定（供本包各处复用）====================

    public static boolean isFaker(SRERole role) {
        return role != null && role.identifier().equals(ID);
    }

    /** 该玩家当前是否是伪造家。对局未开始 / 组件缺失时返回 false。 */
    public static boolean isFaker(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        return isFaker(roleOf(player.level(), player));
    }

    private static SRERole roleOf(Level level, ServerPlayer player) {
        var gw = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(level);
        return gw == null ? null : gw.getRole(player);
    }
}
