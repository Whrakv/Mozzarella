package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.item.ShadowBayonetItem;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 堕化犹大（tainted_judas）——杀手阵营，噬影的背叛者。投稿：三四。
 *
 * <p>核心是商店里的【暗仪刺刀】：右键蓄力即遁入暗影，模型消失、压成贴地的爬行形态，
 * 此时只有打中地上那道影子才伤得到他。蓄力期间穿过的人会被定住并染上暗影标记，
 * 攒够层数直接死亡。详见 {@link JudasShadow}。</p>
 *
 * <p><b>颜色</b>：投稿要求"下 131313、上 ff0b00"的上下渐变。文字是位图渲染，无法按像素行着色
 * （给三四和夏目做渐变时已确认 {@code withColor} 只能整段单色），故降级为在近黑与血红之间
 * 往复的时间流动渐变，与本仓库既有渐变角色同一套机制。</p>
 */
public class JudasRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "tainted_judas");

    /** 渐变端点：近黑 #131313 ↔ 血红 #FF0B00。 */
    private static final int GRADIENT_DARK = 0x131313;
    private static final int GRADIENT_BLOOD = 0xFF0B00;
    /** 一个来回的周期（毫秒）。 */
    private static final float CYCLE_MS = 4000f;

    /** 注册期的静态基准色（非渐变场合用）。 */
    public static final int COLOR = GRADIENT_BLOOD;

    public JudasRole() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 杀手阵营
                true,              // canUseKiller
                MoodType.FAKE,     // 假心情（投稿表 I 列，也是杀手默认）
                Integer.MAX_VALUE, // 投稿表"体力 0"= 无限；宿主里 0 反而是跑不动，无限须传 MAX_VALUE
                true               // 隐藏计分板（与杀手一致）
        );
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        setCanUseInstinct(true);
        setOccupiedRoleCount(1);
    }

    @Override
    public int color() {
        return cycleColor();
    }

    @Override
    public int getColor() {
        return cycleColor();
    }

    /**
     * 近黑 ↔ 血红的三角波往复。
     *
     * <p>公开是给客户端那圈遁影边框用的（{@code JudasShadowHud}）——边框跟着职业色一起呼吸，
     * 比自己另定一个颜色贴切。</p>
     */
    public static int gradientColor() {
        return cycleColor();
    }

    private static int cycleColor() {
        float phase = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS;
        float frac = phase < 0.5f ? phase * 2f : (1f - phase) * 2f;
        return lerpColor(GRADIENT_DARK, GRADIENT_BLOOD, frac);
    }

    private static int lerpColor(int from, int to, float frac) {
        int r = (int) (((from >> 16) & 0xFF) + frac * (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)));
        int g = (int) (((from >> 8) & 0xFF) + frac * (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)));
        int b = (int) ((from & 0xFF) + frac * ((to & 0xFF) - (from & 0xFF)));
        return (r << 16) | (g << 8) | b;
    }

    /**
     * 商店（投稿表 M 列）：暗仪刺刀、长子名分，外加开锁器 / 撬棍 / 停电。
     *
     * <p>开锁器 1.9.14.0 起走自己的配置项（默认 50），不再跟宿主的
     * {@code SREConfig.lockpickPrice} 走——伪造家那边本来就是各家自己标价的。
     * 撬棍仍随宿主。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        SREConfig sre = SREConfig.instance();
        List<ShopEntry> entries = new ArrayList<>();
        // 刺刀带耐久（默认 4 次遁影），用完就断——所以照宿主的刀那样，第二把起打折。
        entries.add(ModShopEntries.withRepurchaseDiscount(ShadowBayonetItem.freshStack(),
                cfg.judasBayonetPrice, ShopEntry.Type.WEAPON,
                cfg.judasBayonetRepurchaseDiscountPercent));
        entries.add(new ShopEntry(new ItemStack(ModItems.BIRTHRIGHT), cfg.judasBirthrightPrice,
                ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), cfg.judasLockpickPrice,
                ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(), sre.crowbarPrice,
                ShopEntry.Type.TOOL));
        entries.add(ModShopEntries.blackout(cfg.judasBlackoutPrice));
        return entries;
    }
}
