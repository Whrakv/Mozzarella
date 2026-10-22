package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 宝生玛格（houshou_margo）——<b>平民阵营</b>，靠"演"吃饭：模仿别人的声音、伪造自己的痕迹，
 * 以及往背包里塞一堆一碰就露馅的假货。实现全在 {@link HoushouMargoLogic}，
 * 数值在 {@code MozzarellaConfig} 的 {@code houshou_margo} 一节。
 *
 * <h3>三块内容（1.14.0.0 投稿表）</h3>
 * <ul>
 *   <li><b>【模仿·伪声】</b>（消耗魔力 1）：按技能键在自己脚下放一段<b>别人的</b>音效，
 *       传播半径默认 18 格；按切换键在"左轮手枪：射击 / 停电"之间换。两条音效各注册成
 *       一个技能定义，所以切换键走的正是宿主那套"多技能循环"（和夏目安安三态洗脑同一机制）。</li>
 *   <li><b>【模仿·痕迹】</b>（消耗魔力 1 + 100 金币 + 180 秒冷却）：<b>从商店买</b>，
 *       买下即在原地留下一具不可移动、无碰撞、打不中的假玩家，<b>本体只有她自己看得见</b>；
 *       在<b>开着直觉的杀手</b>眼里则是一具隐身的、带紫色边框的"神秘玩家"；存续 60 秒。</li>
 *   <li><b>【欺骗】</b>（100 金币一件）：商店卖「虚假物品」——消防斧 / 望远镜 / 存折，
 *       外观与真货一模一样但<b>用不了</b>，买下 10 秒后消失。</li>
 * </ul>
 *
 * <h3>两处需要留意的裁定</h3>
 * <ul>
 *   <li>【模仿·痕迹】的假玩家复用伪造家的 {@link com.mozzarella.entity.FakerDummyEntity}
 *       （皮肤、名字牌、手持物那一套现成），靠一个同步的"痕迹主人"字段区分；
 *       痕迹模式下它<b>不可被点选</b>（{@code isPickable} 为假），所以刀、枪、斧、箭
 *       全都打不到它——子弹会穿身而过，也顺带把伪造家的命中包挡在门外。</li>
 *   <li>【魔力】按项目约定走 {@code RoleData}（不是 CCA）：上限 2、每 60 秒回 1 点、
 *       开局 {@code houshouMargoStartMana}（默认 1）点，数据同步到客户端，
 *       右下角 HUD 显示的就是它（不满时一并显示回满倒计时）。</li>
 * </ul>
 */
public class HoushouMargoRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "houshou_margo");

    /**
     * 职业色（1.14.0.0-alpha.27 第 107 项按用户给定值）：紫罗兰。
     * 直觉里"她的痕迹"也用这个色画边框——在杀手眼中就是一圈紫色的神秘轮廓。
     */
    public static final int COLOR = 0x9070C0;

    /** 商店里【模仿·痕迹】那一行的显示名（图标是盔甲架，只借它当图标与冷却键）。 */
    public static final String TRACE_SHOP_NAME_KEY = "item.mozzarella.houshou_margo.trace";

    public HoushouMargoRole() {
        super(
                ID,
                COLOR,
                true,           // isInnocent = 平民阵营
                false,          // canUseKiller = 无杀手能力
                MoodType.REAL,  // 真心情（平民默认）
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                false           // 不可见局内时间（平民默认）
        );
        // 直觉：<b>不开</b>（1.14.0.0-alpha.27 第 98 项）。宝生玛格不应该能透视任何玩家，
        // 包括她自己留下的痕迹——她对痕迹的"看见"靠的是痕迹本体只对她渲染
        // （见 {@code FakerDummyRenderer}，与直觉是两条互不相干的路）。
        setCanUseInstinctAndNightVision(false);
        // 【模仿·痕迹】与「虚假物品」都在商店里，得能看见金币。
        setCanSeeCoin(true);
        setRoleData(HoushouMargoData::new);
    }

    /** 这个职业是不是宝生玛格。 */
    public static boolean isHoushouMargo(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    @Override
    public List<ShopEntry> getShopEntries(Player player) {
        return HoushouMargoLogic.shopEntries();
    }

    /**
     * 倒下时把尸体里的「虚假物品」立刻抹掉（投稿表原话："若宝生玛格死亡，
     * 则尸体中的「虚假物品」会立刻消失"）。
     *
     * <p>卡片入殓那一刻可能还没搬完，所以这里既当场清一次，也排一次"下一 tick 再清一次"
     * （见 {@link HoushouMargoLogic#scheduleCorpsePurge}）。</p>
     */
    @Override
    public void onDeathWithBody(Player victim, boolean spawnBody, @Nullable Player killer,
            ResourceLocation deathReason, PlayerBodyEntity playerBodyEntity) {
        HoushouMargoLogic.scheduleCorpsePurge(playerBodyEntity);
    }
}
