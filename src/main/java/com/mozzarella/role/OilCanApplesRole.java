package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 富士犯（oil_can_apples）——中立阵营，玩法与宿主的<b>纵火犯</b>（{@code stupid_express:arsonist}）
 * 几乎完全一致，只是换了壳：用「红富士」（原版苹果 {@code minecraft:apple}）喂人、用「古典鸡尾酒」
 * （{@code trainmurdermystery:old_fashioned}）激发饱腹感。见 {@code docs/roles/富士犯.md}。
 *
 * <h3>与纵火犯的差异（用户 1.14.0.0 定稿）</h3>
 * <ul>
 *   <li><b>职业颜色</b>＝苹果红（{@link #COLOR}），<b>"已被喂苹果"的玩家在富士犯的直觉里也用同一个颜色</b>，
 *       其余玩家灰色——与纵火犯那套"被泼油用职业色、其余灰色"一一对应；</li>
 *   <li><b>外观替换</b>：局内存在富士犯时，红富士与古典鸡尾酒的<b>材质</b>分别换成汽油桶与打火机
 *       （纯客户端渲染替换，物品与行为完全不变，见 {@code client.OilCanApplesItemSkinMixin}）；</li>
 *   <li>与纵火犯<b>互斥</b>（{@code addTwoWayOpposingRole}），同一局不会同时出现。</li>
 * </ul>
 *
 * <p>数值沿用纵火犯：浇苹果冷却 {@code 45 - 5/3 × 存活人数} 秒（存活 &gt; 15 人时固定 20 秒）、
 * 激发门槛为被喂食人数 ≥ 存活人数的 {@value #IGNITE_RATIO_HINT}、激发后 20 秒共用冷却、
 * 失败（人数不足）时自己撑死。</p>
 */
public class OilCanApplesRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "oil_can_apples");

    /** 苹果红：职业色，同时也是"已被喂苹果"玩家在直觉里的高亮色。 */
    public static final int COLOR = 0xD8382C;

    /** 直觉可视半径（格）——纵火犯同样是 40 格，超出即不给高亮。 */
    public static final double INSTINCT_RANGE = 40.0;

    /** 激发饱腹感所需比例：被喂苹果人数 ≥ 存活人数 × 该值。 */
    public static final double IGNITE_RATIO = 0.3;

    /**
     * 所需被喂食人数：<b>向下取整</b>（与宿主纵火犯的 {@code (int) (alive * 0.3)} 同一口径）。
     *
     * <p>HUD（客户端）与服务端判定必须都走这一个函数，否则人数不是 10 的倍数时两边会对不上
     * （1.14.0.0-alpha.22 第 72 项）。</p>
     */
    public static int requiredFed(int aliveCount) {
        return (int) (aliveCount * IGNITE_RATIO);
    }

    /** 文档用：比例的文字形式（注释里没法拼常量，单独放一个字符串常量）。 */
    public static final String IGNITE_RATIO_HINT = "30%";

    /** 失明时长 = 撑死延迟（tick）。 */
    public static final int STUFFED_DELAY_TICKS = 40;

    /** 激发后的共用冷却（tick）：与纵火犯一样防刷，冷却期间再按不会自杀。 */
    public static final int IGNITE_COOLDOWN_TICKS = 20 * 20;

    public OilCanApplesRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = false（中立）
                false,             // canUseKiller = false
                MoodType.FAKE,     // 假心情（与纵火犯一致）
                -1,                // 体力：与纵火犯一致
                true               // 可见局内时间
        );
        setCanUseInstinctAndNightVision(true);
        setDefaultEnableNeededPlayerCount(12);
        setRoleData(OilCanApplesData::new);
    }

    /** 这个职业是不是富士犯。 */
    public static boolean isOilCanApples(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    /**
     * 商店：<b>只有【开锁器】一条</b>（用户 2026/9/30 追加的需求）。
     *
     * <p>宿主自己给纵火犯的商店也是这么一条——{@code RoleShopHandler} 里
     * {@code NECROMANCER_SHOP}（死灵法师 / 纵火犯 / 猫死灵法师三家共用）只摆了一把 100 金币的开锁器。
     * 富士犯同样没有任何攻击手段，进不去锁着的车厢就等于做不了任务，
     * 所以照宿主的价目给一条开门的门路；价格可配，设成 0 就不上架。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        int price = MozzarellaConfig.get().oilCanApplesLockpickPrice;
        if (price <= 0) {
            return List.of();
        }
        List<ShopEntry> entries = new ArrayList<>(1);
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), price, ShopEntry.Type.TOOL));
        return entries;
    }
}
