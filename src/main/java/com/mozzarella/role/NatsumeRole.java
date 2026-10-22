package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/**
 * 夏目安安（natsume_anan）——平民阵营，骨架玩法对齐宿主"作家"（writer）：平民、专属商店卖"书与笔"
 * （可写书），可看金币。与作家的差异（本模组定制）：
 * <ul>
 *   <li><b>非彩蛋</b>：作家是 {@code EggRole}（2% 彩蛋概率），本角色用 {@link NormalRole}，走普通平民池
 *       正常概率（和稀音等自定义平民一致）；</li>
 *   <li><b>体力更低</b>：疾跑体力 = 普通平民的 60%（注册期按 {@link TMMRoles#CIVILIAN_MAX_SPRINT_TICKS}
 *       计算传入）；</li>
 *   <li><b>颜色</b>：名字白→紫渐变（渐变渲染见客户端，参考本模组"三四"角色的做法）；此处 {@link #COLOR}
 *       是非渐变场合（公告/计分板等）用的紫端单色；</li>
 *   <li><b>专属技能【洗脑】</b>：三态（使用物品 / 切换物品 / 瞄准），花费金币，见 {@code NatsumeBrainwash}
 *       （后续阶段接入）。</li>
 * </ul>
 *
 * <p>作家的深层机制（署名成书、读书任务判定、画家在场送画板）按需求不复刻。</p>
 */
public class NatsumeRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "natsume_anan");

    /** 名字白→紫渐变的紫端基准色；注册期传入的静态基准，实际显示由 {@link #getColor()} 动态覆盖。 */
    public static final int COLOR = 0xC9A0FF;

    /** 渐变两端：纯白 ↔ 鲜紫。 */
    private static final int GRADIENT_WHITE = 0xFFFFFF;
    private static final int GRADIENT_PURPLE = 0x9A3CFF;
    /** 一个完整来回（白→紫→白）的周期（毫秒）。 */
    private static final float CYCLE_MS = 3000f;

    public NatsumeRole(int maxSprintTime) {
        super(
                ID,
                COLOR,
                true,           // isInnocent = 平民阵营
                false,          // canUseKiller = 无杀手能力
                MoodType.REAL,  // 真心情
                maxSprintTime,
                false           // 不可见局内时间（平民默认）
        );
        // 洗脑技能需花费金币，须能看到金币（作家亦 setCanSeeCoin(true)）。
        setCanSeeCoin(true);
    }

    // ==================== 白→紫渐变名（同"三四"SoyokokodaRole 的机制）====================
    // 宿主一切用到职业色的地方——职业公告、职业介绍、征召/回放屏，以及杀手直觉的穿墙"透视"高亮——
    // 都读 color()/getColor()。这里返回随时间往返的白↔紫插值，即可让上述所有场合连同透视高亮一起渐变，
    // 无需 mixin 名字牌（世界里玩家头顶浮名在对局中本就被宿主禁用）。

    @Override
    public int color() {
        return cycleColor();
    }

    @Override
    public int getColor() {
        return cycleColor();
    }

    /** 三角波 0→1→0，白↔紫平滑往返。 */
    private static int cycleColor() {
        float phase = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS; // [0,1)
        float frac = phase < 0.5f ? phase * 2f : (1f - phase) * 2f;              // [0,1] 往返
        return lerpColor(GRADIENT_WHITE, GRADIENT_PURPLE, frac);
    }

    private static int lerpColor(int from, int to, float frac) {
        int r = (int) (((from >> 16) & 0xFF) + frac * (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)));
        int g = (int) (((from >> 8) & 0xFF) + frac * (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)));
        int b = (int) ((from & 0xFF) + frac * ((to & 0xFF) - (from & 0xFF)));
        return (r << 16) | (g << 8) | b;
    }

    /** 和作家一样：专属商店卖"书与笔"（可写书），100 金币。 */
    @Override
    public List<ShopEntry> getShopEntries() {
        return List.of(new ShopEntry(Items.WRITABLE_BOOK.getDefaultInstance(), 100, ShopEntry.Type.TOOL));
    }
}
