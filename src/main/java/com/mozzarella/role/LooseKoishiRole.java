package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 恋跳·古明地恋（loose_koishi）——亡命徒模式专属职业（1.13 计划第七节）。
 *
 * <p>机制照搬古明地恋（{@link KoishiRole}），四处差异（用户逐条裁定）：</p>
 * <ul>
 *   <li><b>可透视其他的恋跳·古明地恋</b>：两恋跳恋之间默认完全按无意识被动（4 格以外不可见），
 *       <b>唯一例外</b>是两者之间有墙体等视野遮挡（无视线）时互相透视（隔墙轮廓，客户端渲染）；
 *       无遮挡时无透视轮廓，进入 4 格范围才照常可见并按正常被动暴露。</li>
 *   <li><b>进入视野后不再具有发光轮廓</b>：暴露只让观察者"看见"她，不再有任何发光/高亮渲染。</li>
 *   <li><b>刀不再有击杀冷却</b>：初始刀冷却与命中缩减均不适用（见
 *       {@link KoishiRole#applyInitialKnifeCooldown} 与 {@code KoishiKnifeCooldownMixin}）。</li>
 *   <li><b>持续可见时间下降至 5 秒</b>：暴露者 5 秒没看见她即恢复隐身
 *       （普通恋恋默认 60 秒，{@link #exposureTicks()} 覆盖；1.12.2.24 zh 文本整理定稿为 5 秒）。</li>
 * </ul>
 *
 * <p>只在亡命徒模式（{@link LooseKoishiGameMode}）开局分配，不参与普通对局的职业池；
 * 同局可能存在<b>多名</b>恋跳恋——暴露表已按玩家存储（{@code KoishiRole.EXPOSED}），互不串台。</p>
 */
public class LooseKoishiRole extends KoishiRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "loose_koishi");

    /** 恋跳恋的持续可见时间（秒）：暴露者这么久没看见她，能力恢复。 */
    private static final int VISIBLE_SECONDS = 5;

    public LooseKoishiRole() {
        super(ID);
        // Bug 修复 48：亡命徒模式中立化——阵营改中立，但保留杀手直觉，且被直觉照出时显示红色（像杀手）
        setNeutrals(true);
        setCanUseKiller(false);
        setCanUseInstinct(true);
        setBeSeenInstinctType(io.wifi.starrailexpress.api.InstinctType.custom(0xFFFF0000),
                io.wifi.starrailexpress.api.InstinctType.custom(0xFFFF0000));
        // 亡命徒模式职业不进普通职业池、不被其它职业变换
        setDefaultMax(0);
        setCanBeRandomedByOtherRoles(false);
    }

    @Override
    protected int exposureTicks() {
        return VISIBLE_SECONDS * 20;
    }

    // Bug 修复 54：恋跳恋没有无聊机制（继承的无聊倒计时关闭）
    @Override
    protected boolean hasBoredom() {
        return false;
    }

    /** Bug 修复 69：恋跳恋初始物品 = 撬棍（刀仍由 onInit 发放）。 */
    @Override
    public List<net.minecraft.world.item.ItemStack> getDefaultItems() {
        return List.of(io.wifi.starrailexpress.index.TMMItems.CROWBAR.getDefaultInstance());
    }

    /** Bug 修复 69：恋跳恋不能使用商店。 */
    @Override
    public List<io.wifi.starrailexpress.util.ShopEntry> getShopEntries() {
        return List.of();
    }

    // ==================== 便捷判定 ====================

    public static boolean isLooseKoishi(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isLooseKoishi(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isLooseKoishi(game.getRole(player));
    }
}
