package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 雾影（fog_shadow，原名「魇形」）——中立阵营的恐吓者。投稿：三四。
 *
 * <p>安全时间一结束，本相就开始显现：他不再能被看见、不再能被本能透视、也不再能被别人打死。
 * 代价是他<b>完全没有攻击手段</b>——不给刀、不给枪、捡不起左轮，唯一能做的事是让人看见自己。</p>
 *
 * <p><b>【显形】</b>只能在<b>刚完成一个任务</b>之后的窗口里发动，持续几秒。这几秒里他现形、
 * 缠着黑烟，范围内所有人的视角被强制拧向他；每个看着他的平民 / 警长会以数倍速率掉理智，
 * 并为他提供恐惧值。恐惧值攒够 {@code 开局人数 × 每人份额} 即独立获胜。</p>
 *
 * <p>显形是唯一的可攻击窗口：这几秒里挨一下并不会死，而是被打断显形、倒扣恐惧值，
 * 并按对方用的武器给出补偿（见 {@link FogShadowLogic#onManifestHit}）。</p>
 *
 * <p><b>为什么不继承 {@code CustomWinnerRole}</b>：那套要重写 {@code checkWin}，一旦重写就有可能
 * 压住其它阵营的结算。雾影按裁定 1 必须"不阻挡其它阵营结算"，所以照搬宿主<b>秉烛人</b>的做法——
 * 老老实实做普通角色、完全不碰 {@code checkWin}，恐惧值达标的那一刻自己去调
 * {@code RoleUtils.customWinnerWin}（见 {@link FogShadowLogic#checkWin}）。</p>
 *
 * <p>状态机与全部被动见 {@link FogShadowLogic}，注视判定见 {@link FogShadowGaze}。
 * 设计与裁定见 {@code docs/roles/雾影.md}。</p>
 */
public class FogShadowRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
            "fog_shadow");

    /** 投稿表 C 列 070707——近乎纯黑。 */
    public static final int COLOR = 0x070707;

    public FogShadowRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 非乘客阵营
                false,             // canUseKiller = 没有杀手能力（他压根没有攻击手段）
                MoodType.FAKE,     // 假心情：自己的理智不会掉
                Integer.MAX_VALUE, // 表格"体力 0 = 无限"，宿主里 0 反而是跑不动，无限须传 MAX_VALUE
                true               // 可见局内时间
        );
        setNeutrals(true);
        setCanSeeCoin(true);
        // 裁定 16：完全无害。捡不起左轮。
        setAbleToPickUpRevolver(false);
        // 本相：任何人的本能透视都看不到他（开 / 关两种状态都设成 NONE）。
        setBeSeenInstinctType(InstinctType.NONE, InstinctType.NONE);
        // 他自己则有一套普通透视。别和上面那条搞混：那条管"别人怎么看他"，这条管"他怎么看别人"。
        //
        // 这里<b>不能</b>照小丑（JESTER）直接写 OBSERVER_ROLE_COLOR：它取的是
        // "旁观者（也就是雾影自己）的职业色"，而投稿把雾影定为 070707 近乎纯黑
        // （小丑是亮紫 BA55D3 才看着正常），照抄的结果是场上所有人都被涂成黑的。
        // 也不能换 TARGET_ROLE_COLOR ——那等于把全场职业白送给他。
        // 故单独给一个颜色，并用 customWithFunction 每次现读配置，改完即时生效
        // （setToggledOnInstinctType 本身只在注册时读一次）。
        //
        // 距离上限照宿主强盗写（"杀手直觉只能透视半径 10 格内的玩家"）：那边是在
        // InstinctManager.getDefaultKillerAliveInstinct 里一句 distanceTo >= 10 就 disallow；
        // 我们这条函数返回 NONE 即可——InstinctManager 拿到 NONE 会直接 no()，不画高亮。
        setCanUseInstinctAndNightVision(true);
        setToggledOnInstinctType(InstinctType.customWithFunction((self, target, selfRole, targetRole) -> {
            MozzarellaConfig live = MozzarellaConfig.get();
            int range = live.fogShadowInstinctRange;
            if (range > 0 && (self == null || target == null || self.distanceTo(target) > range)) {
                return InstinctType.NONE;
            }
            return InstinctType.custom(0xFF000000 | (live.fogShadowInstinctColor & 0xFFFFFF));
        }));
        // 投稿表 Q 列填"禁用"：其他职业不能被变换成雾影（赌徒之类的随机池里也不出现）。
        setCanBeRandomedByOtherRoles(false);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    /**
     * 商店两件。
     *
     * <p>【无处可逃】买下即<b>立刻显形</b>，不进背包、没有道具，而且绕过"必须刚完成任务"的窗口
     * 限制——这才对得起这个名字（裁定 9）。{@code onBuy} 返回 true 就算购买成功、照常扣钱，
     * 不需要给任何物品；宿主自己就有这种先例（{@code SeekerRole} 里那条"买了直接停电"）。</p>
     *
     * <p>【开锁器】是宿主原版那把（{@code TMMItems.LOCKPICK}）。雾影没有任何攻击手段，
     * 进不去锁着的车厢就等于做不了任务、也就攒不了恐惧值，所以给他留一条开门的路。
     * 价格可配，设成 0 就不上架。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>(2);
        entries.add(new ShopEntry(ModItems.NOWHERE_TO_RUN.getDefaultInstance(),
                cfg.fogShadowNowhereToRunPrice, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(Player player) {
                return player instanceof ServerPlayer sp && FogShadowLogic.forceManifest(sp);
            }
        });
        if (cfg.fogShadowLockpickPrice > 0) {
            entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(),
                    cfg.fogShadowLockpickPrice, ShopEntry.Type.TOOL));
        }
        return entries;
    }

    /**
     * 完成任务 → 开启显形窗口。
     *
     * <p>宿主在 {@code SREPlayerTaskComponent#serverTick} 发完奖励后会走
     * {@code RoleMethodDispatcher.callOnFinishQuest} 到这里，所以不需要任何 mixin。</p>
     */
    @Override
    public void onFinishQuest(Player player, String quest) {
        super.onFinishQuest(player, quest);
        if (player instanceof ServerPlayer sp) {
            FogShadowLogic.openWindow(sp);
        }
    }

    // ==================== 便捷判定 ====================

    public static boolean isFogShadow(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isFogShadow(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isFogShadow(game.getRole(player));
    }
}
