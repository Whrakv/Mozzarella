package com.mozzarella.poll;

import java.util.ArrayList;
import java.util.List;

/**
 * 一条职业投稿（来自《职业设计文档》表格的一行）。
 *
 * <p>名称 / 目标 / 描述 / 各栏细节<b>直接存字符串而不走 lang 键</b>：这些是投稿人写的原文，
 * 没有译文可言，塞进 lang 文件只会让 en_us 原样复制一遍中文，还多几百个键要维护。
 * 界面自身的文案（标题、按钮、栏目名）仍然走 lang。</p>
 *
 * @param key         唯一键，投票记录以它为准；同名投稿靠 {@code _2}/{@code _3} 后缀区分
 * @param name        职业名称
 * @param faction     阵营（分组 / 配色）
 * @param goal        职业目标（<b>详情页里的一栏</b>，也是区分同名投稿的关键）
 * @param cheer       应援语（表格里的"应援语"一栏：卡片与详情页头部的副标题；绑定投稿取
 *                    {@link #cheerAll()}，把每一份的都应援出来）
 * @param author      作者；新版表格已经没有作者列，靠老表按 id+目标 找回，找不到就是空串
 * @param color       主色（表格里的"职业颜色"，各种写法已统一成 0xRRGGBB）
 * @param color2      渐变副色，纯色投稿为 -1
 * @param description 职业描述全文（含换行）
 * @param sections    其余各栏（故事 / 心情 / 物品 / 商店 / 刷新限制…），空栏不收
 * @param members     <b>绑定投稿</b>才用：表格里互为"绑定职业"的几份投稿，合并成一项候选，
 *                    这里放着它们各自的信息（名称 / 阵营 / 目标 / 应援语 / 描述 / 各栏），详情页分开画。
 *                    普通投稿为空表，沿用上面那套单份字段。
 */
public record PollRole(String key, String name, PollFaction faction, String goal, String cheer,
                       String author, int color, int color2, String description,
                       List<Section> sections, List<Member> members) {

    /** 详情页里的一栏。 */
    public record Section(String key, String text) {

        public String titleKey() {
            return "screen.mozzarella.poll.field." + key;
        }
    }

    /**
     * 绑定投稿里的<b>单份</b>投稿：自己那套阵营、目标、描述与各栏。
     *
     * <p>合并后的 {@link PollRole#goal()} 只用于卡片（取第一份，卡片一行放不下两份），
     * 详情页画的、以及阵营筛选用的都是这里的分份信息。</p>
     *
     * @param factionLabel 表格原话的阵营名（"平民阵营" / "杀手方中立阵营"…），详情页里显示用
     * @param faction      归一化后的阵营分类：筛选按钮按它归类，一份绑定投稿因此能同时落在两个阵营里
     * @param color        这一份自己的职业颜色（表格里的"职业颜色"）：合并后的名字按它分段着色
     * @param cheer        这一份自己的应援语；卡片与详情页头部会把每一份的都应援出来
     */
    public record Member(String name, String factionLabel, PollFaction faction, int color, String goal,
                         String cheer, String description, List<Section> sections) {
    }

    /** 是不是绑定投稿（合并了多份投稿）。 */
    public boolean isJoint() {
        return !members.isEmpty();
    }

    /**
     * 这一项算不算某个阵营分类。
     *
     * <p>绑定投稿不是"绑定阵营"：它按各份投稿的阵营归类，所以蘑菇大师＆牧羊人同时落在平民与
     * 杀手方中立两个标签下（各自勾选也都能筛到）；{@link PollFaction#BOUND} 标签留着，
     * 只由条目自身的 {@link #faction()} 命中。</p>
     */
    public boolean inFaction(PollFaction target) {
        if (target == null) {
            return true;
        }
        if (this.faction == target) {
            return true;
        }
        for (Member member : members) {
            if (member.faction() == target) {
                return true;
            }
        }
        return false;
    }

    /**
     * 应援语，绑定投稿把每一份的都应援一遍（去重、保持顺序，用半角 {@code " / "} 连起来）。
     *
     * <p>卡片第二行与详情页头部共用这一份文案：原来只显示第一份的，另一份的应援语等于白写。</p>
     */
    public String cheerAll() {
        List<String> parts = new ArrayList<>();
        if (isJoint()) {
            for (Member member : members) {
                addCheer(parts, member.cheer());
            }
        }
        if (parts.isEmpty()) {
            addCheer(parts, cheer);
        }
        return String.join(" / ", parts);
    }

    private static void addCheer(List<String> parts, String text) {
        if (text == null || text.isBlank() || parts.contains(text)) {
            return;
        }
        parts.add(text);
    }

    /** 绑定投稿里各份的阵营名（表格原话），普通投稿为空表。 */
    public List<String> memberFactionLabels() {
        List<String> labels = new ArrayList<>();
        for (Member member : members) {
            if (member.factionLabel() != null && !member.factionLabel().isBlank()
                    && !labels.contains(member.factionLabel())) {
                labels.add(member.factionLabel());
            }
        }
        return labels;
    }

    public boolean hasGradient() {
        return color2 >= 0;
    }
}
