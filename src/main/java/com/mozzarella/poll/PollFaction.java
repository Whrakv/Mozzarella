package com.mozzarella.poll;

import java.util.Locale;

/**
 * 局外投票里的阵营分类（只用于分组与配色，和对局内的阵营判定无关）。
 *
 * <p>颜色不取宿主的阵营色：这里是纯 GUI 用色，要在深色卡片背景上足够亮，
 * 所以统一往亮里挑了一档。</p>
 */
public enum PollFaction {

    KILLER(0xFF5C5C),
    SHERIFF(0x5B9BFF),
    INNOCENT(0x5CE07A),
    /** 中立：橙。 */
    NEUTRAL(0xE07A3C),
    /**
     * 杀手方中立：紫。
     *
     * <p>它和 {@link #NEUTRAL} 是两个阵营，颜色必须一眼分得开：原来两个都是橙系
     * （{@code 0xFFC44D} / {@code 0xE07A3C}），列表里几乎看不出区别，现在把紫分给它。</p>
     */
    KILLER_NEUTRAL(0xB58CFF),
    /**
     * 绑定投稿（表格里互为"绑定职业"的几份投稿合并成一项）。
     *
     * <p>它不是一个真阵营，而是"这几份投稿绑在一起投"的标记，取一个与各个阵营色都不撞的青：
     * 既不同于平民绿/警长蓝，也不再占用杀手方中立那支紫。</p>
     */
    BOUND(0x3FCFC0);

    /** 分组标签与筛选按钮用色。 */
    public final int color;

    PollFaction(int color) {
        this.color = color;
    }

    public String translationKey() {
        return "screen.mozzarella.poll.faction." + name().toLowerCase(Locale.ROOT);
    }

    /** 筛选标签用的短名（"杀手方中立"在标签行里放不下）。 */
    public String shortTranslationKey() {
        return translationKey() + ".short";
    }
}
