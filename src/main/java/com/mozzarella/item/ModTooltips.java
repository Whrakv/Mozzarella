package com.mozzarella.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * 第 229 项（用户 10/1）：本模组所有物品描述的<b>唯一</b>出口。
 *
 * <h3>为什么要收口</h3>
 * <p>改这一项之前，描述有<b>两条互不知情的来路</b>：</p>
 * <ol>
 *   <li>各物品类覆写的 {@code appendHoverText}（如 {@code FateGuidanceItem}、{@code SniperAmmoItem}）；</li>
 *   <li>{@code MozzarellaClient} 里那条"扫全命名空间"的 {@code ItemTooltipCallback}：
 *       它对 {@code mozzarella:} 的每件物品按 {@code item.mozzarella.<名字>.desc} / {@code .desc1} /
 *       {@code .desc2} 去查 lang，查到就补一行灰字。</li>
 * </ol>
 * <p>第 1 条与第 2 条读的是<b>同一个 lang 键</b>，于是像【命运的指引】这种"键叫 {@code .desc}、
 * 又自己写了 {@code appendHoverText}"的物品，tooltip 里同一段描述就出现<b>两份</b>——
 * 这就是用户报的"物品描述多了一份"。</p>
 *
 * <h3>现在的口径</h3>
 * <ul>
 *   <li><b>唯一来路</b>：只有 {@code appendHoverText}（那条客户端回调已删除），
 *       所以一段描述在 tooltip 里必然只出现一次；</li>
 *   <li><b>唯一入口</b>：本类的 {@link #addDesc}——位置、颜色、斜体三项都由它决定，
 *       各物品类不要再自己拼 {@code Component.translatable(...).withStyle(...)}；</li>
 *   <li><b>位置</b>：调用方必须把它当作 {@code appendHoverText} 里的<b>第一个 add</b>
 *       （先于 {@code super.appendHoverText} 与任何其它行），描述就落在物品名正下方；</li>
 *   <li><b>样式</b>：淡灰 + <b>显式</b> {@code withItalic(false)}。只写
 *       {@code ChatFormatting.GRAY} 不会去掉原版工具提示的默认斜体，必须显式关掉。</li>
 * </ul>
 *
 * <h3>与宿主的关系（本项第 5 点）</h3>
 * <p>宿主 {@code RoleUtils#getRoleOrModifierOrItemDescription(Item)} 会按
 * {@code getDescriptionId() + ".desc"} 去 lang 里找<b>物品的简介</b>，用在职业介绍界面
 * （{@code RoleIntroduceScreen} 的物品页）。也就是说我们这套 {@code item.mozzarella.<名字>.desc}
 * 命名是宿主<b>主动认的</b>约定——宿主界面直接复用我们这一份文本，不需要我们再单独写
 * {@code ex.item.desc.*}。所以"让位"的结论是：<b>键名照旧、文本只留一份</b>，
 * 我们只负责把它放进 tooltip，宿主那边自然会读同一个键，两边不会各写一份。</p>
 */
public final class ModTooltips {

    /**
     * 描述统一样式：淡灰、无斜体。
     *
     * <p>{@code ChatFormatting.GRAY} 只管颜色，工具提示默认的斜体得靠
     * {@code withItalic(false)} 显式关掉。</p>
     */
    public static final Style DESC_STYLE = Style.EMPTY
            .withColor(ChatFormatting.GRAY)
            .withItalic(false);

    private ModTooltips() {
    }

    /**
     * 保留语义色的行（里恩那套"红=核心 / 青=参数"的分色说明）：颜色照旧，
     * 但仍然<b>显式关掉斜体</b>——用户要求"无斜体"针对的是整块物品描述。
     */
    public static Style colored(ChatFormatting color) {
        return Style.EMPTY.withColor(color).withItalic(false);
    }

    /**
     * 把 lang 键 {@code key} 的描述放到 tooltip 里（每个 {@code \n} 折成一行）。
     *
     * <p><b>必须由 appendHoverText 的第一个 add 调用</b>，描述才会待在物品名正下方。</p>
     *
     * <p>多行是按 {@code \n} 拆成多个 Component 的，与删掉的那条客户端回调口径一致——
     * 一段文本里写 {@code \n} 仍然照常换行，不会退化成一行长句。</p>
     */
    public static void addDesc(List<Component> tooltip, String key, Object... args) {
        String text = Component.translatable(key, args).getString();
        for (String line : text.split("\n")) {
            tooltip.add(Component.literal(line).withStyle(DESC_STYLE));
        }
    }

    /**
     * 2.4.4：补一行宿主的「该物品他人不可见」（{@code starrailexpress.tip.invisible}）。
     *
     * <p>宿主自己的那批"手持时他人不可见"物品（防御药剂、便签、水晶球…）都由
     * {@code CustomItem#appendHoverText} 自带这一行；我们的物品是普通 {@code Item}，
     * 进了 {@code TMMItems.INVISIBLE_ITEMS} 之后<b>渲染</b>会对齐，但那一行文字得自己补，
     * 否则玩家看不出它为什么在别人眼里是空的。</p>
     */
    public static void addInvisibleTip(List<Component> tooltip) {
        tooltip.add(Component.translatable("starrailexpress.tip.invisible")
                .withStyle(style -> style.withItalic(false)));
    }
}
