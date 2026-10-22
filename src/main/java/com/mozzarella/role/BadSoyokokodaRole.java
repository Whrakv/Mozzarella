package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 凑so（bad_soyokokoda）——杀手阵营的狙击手。投稿：soyokokoda，职业设计表第 39 行。
 *
 * <p>目标是"静待时机，一击毙命"。他<b>只有一把狙击枪</b>：商店里买不到刀、左轮、手榴弹，
 * 能买的杀人手段就是几种马格南子弹。一枪一命，但每一枪都在向全场自报家门——</p>
 *
 * <ul>
 *   <li><b>开一枪，全图都听得见</b>，而且自己会被<b>全场穿墙高亮</b>三秒（可配）。
 *       杀人之后狙击枪还要冷却一分钟。</li>
 *   <li><b>消音马格南</b>：这一枪只在六格内听得见，也不高亮。贵一点。</li>
 *   <li><b>穿墙马格南</b>：射线完全无视地形，隔着几堵墙用杀手直觉锁人就能开；
 *       代价是高亮八秒——开完这一枪，全场都知道你在哪。</li>
 *   <li><b>爆破马格南</b>（第 271 项）：命中墙体或玩家后在弹着点<b>爆炸</b>，
 *       爆炸那一套与宿主手榴弹逐项一致（半径 4、爆炸击杀、音效与粒子），
 *       售价也照宿主的手榴弹价走（现读 {@code SREConfig.grenadePrice}）。</li>
 *   <li><b>主动技能【隐匿行踪】</b>：隐身十秒（手持物不隐）。隐身中开枪立刻现形；
 *       但如果在<b>刚开完枪、正高亮着</b>的时候按技能，高亮当场抹掉、转进五秒隐身
 *       外加三秒加速——那是他唯一的脱身窗口。</li>
 * </ul>
 *
 * <p>拿着狙击枪的时候他自己带缓慢（可配），架枪的人跑不动。命中一定距离外的目标无视护盾
 * （阈值可配 {@code badSoyokokodaShieldBypassRange}，默认 50），
 * 这条是宿主狙击枪自带的规则，我们接管开火流程后原样保留。</p>
 *
 * <p>开火整条流程被我们从宿主手里接管了（{@code BadSoyokokodaSniperMixin}），
 * 原因与细节见 {@link BadSoyokokodaLogic}。完整设计与裁定见 {@code docs/roles/凑so.md}。</p>
 */
public class BadSoyokokodaRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "bad_soyokokoda");

    /** 投稿表 C 列：#696969（dim gray）。 */
    public static final int COLOR = 0x696969;

    /** 举枪 debuff 每次刷新的持续时间，要盖过下一次 serverTick 的间隔。 */
    private static final int HELD_EFFECT_REFRESH_TICKS = 30;

    /**
     * @param maxSprintTime 体力（刻）。投稿表 I 列填 10 秒，注册时按配置换算。
     */
    public BadSoyokokodaRole(int maxSprintTime) {
        this(ID, maxSprintTime);
    }

    /** 供亡命凑so（{@link LooseSoyokokodaRole}）传自己的职业 ID。 */
    protected BadSoyokokodaRole(ResourceLocation id, int maxSprintTime) {
        super(
                id,
                COLOR,
                false,             // isInnocent = 杀手阵营
                true,              // canUseKiller = 自带杀手直觉、无法拾取左轮
                MoodType.FAKE,     // 假心情（投稿表 H 列，也是杀手默认）
                maxSprintTime,
                true
        );
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        setCanUseInstinct(true);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
        // 投稿表 Q 列填"启用"：允许别的职业被变换成凑so，保持默认即可，不调 setCanBeRandomedByOtherRoles。
    }

    /**
     * 开局：狙击枪 + 倍镜（投稿表 K 列），子弹数走配置。
     *
     * <p>投稿的初始物品里<b>没有子弹</b>——用户裁定按投稿走，默认 0 发。
     * 也就是说他开场必须先攒够 125 才打得出第一枪，前期是纯潜伏。
     * 觉得太苦就把 {@code badSoyokokodaStartingBullets} 调上去。</p>
     */
    @Override
    public List<ItemStack> getDefaultItems() {
        List<ItemStack> items = new ArrayList<>();
        items.add(TMMItems.SNIPER_RIFLE.getDefaultInstance());
        items.add(TMMItems.SCOPE.getDefaultInstance());
        int remaining = Math.max(0, MozzarellaConfig.get().badSoyokokodaStartingBullets);
        int perStack = TMMItems.MAGNUM_BULLET.getDefaultInstance().getMaxStackSize();
        while (remaining > 0) {
            int n = Math.min(remaining, perStack);
            items.add(new ItemStack(TMMItems.MAGNUM_BULLET, n));
            remaining -= n;
        }
        return items;
    }

    /**
     * 商店（投稿表 L 列）：马格南子弹 + 开锁器 + 撬棍。
     *
     * <p>这是<b>整份覆盖</b>默认杀手商店——投稿写着"你无法在杀手商店购买除了马格南子弹以外的
     * 任何用于杀人的道具"，所以刀 / 左轮 / 手榴弹 / 疯狂模式 / 短管霰弹枪一件都不上架。
     * 开锁器与撬棍留着是因为它们不是杀人道具，且投稿点名了。</p>
     *
     * <p><b>第 271 项</b>新增【爆破马格南】（{@code mozzarella:explosive_magnum}）：
     * 命中墙体或玩家后爆炸、爆炸效果与手榴弹一致。它的价格<b>不写死、也不进我们的配置项</b>——
     * 现读宿主的 {@code SREConfig.grenadePrice}（{@code RoleShopHandler} 里给杀手商店上架手榴弹
     * 用的就是这一项，第 2106 行），宿主哪天改价我们自动跟着走，
     * 与 {@code HaiqingRole} / {@code ClusterRole} 读 {@code SREConfig} 默认价是同一个做法。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(new ShopEntry(TMMItems.MAGNUM_BULLET.getDefaultInstance(),
                cfg.badSoyokokodaMagnumPrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(new ItemStack(ModItems.PENETRATING_MAGNUM),
                cfg.badSoyokokodaPenetratingMagnumPrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(new ItemStack(ModItems.SILENCED_MAGNUM),
                cfg.badSoyokokodaSilencedMagnumPrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(new ItemStack(ModItems.PIERCING_MAGNUM),
                cfg.badSoyokokodaPiercingMagnumPrice, ShopEntry.Type.WEAPON));
        // 第 271 项：爆破马格南 —— 价格与手榴弹一致（现读宿主配置，默认 330，同 ClusterRole/PigBoRole 的写法）
        entries.add(new ShopEntry(new ItemStack(ModItems.EXPLOSIVE_MAGNUM),
                SREConfig.instance().grenadePrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(),
                cfg.badSoyokokodaLockpickPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(),
                cfg.badSoyokokodaCrowbarPrice, ShopEntry.Type.TOOL));
        return entries;
    }

    /** 手持狙击枪时给自己上缓慢——架着枪的人跑不动（投稿原文）。等级可配，0 = 不上。 */
    @Override
    public void serverTick(ServerPlayer player) {
        super.serverTick(player);
        // 第 134 项：代偿抹掉高亮之后，剩下的高亮时间到点要原样续上
        BadSoyokokodaLogic.tickPendingHighlight(player);
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).is(TMMItems.SNIPER_RIFLE)) {
            return;
        }
        int level = MozzarellaConfig.get().badSoyokokodaHeldSlownessLevel;
        if (level <= 0) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                HELD_EFFECT_REFRESH_TICKS, level - 1, false, false, false));
    }

    // ==================== 便捷判定 ====================

    public static boolean isBadSoyokokoda(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isBadSoyokokoda(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isBadSoyokokoda(game.getRole(player));
    }
}
