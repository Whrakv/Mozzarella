package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.poll.PollRole;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * 单条投稿的详情页：把《职业设计文档》里那一行的全文摊开——描述、故事、新增物品、
 * 商店、刷新限制等等，投票前能看清自己在投什么。
 *
 * <p>由 {@link RolePollScreen} 的"详情"按钮或右键卡片打开，返回时回到原界面（选择不丢，
 * 因为父界面实例是原样带回去的）。这里也能直接投票，省得看完还要退出去找。</p>
 */
@Environment(EnvType.CLIENT)
public class RolePollDetailScreen extends Screen {

    private static final int BG_TOP = 0xF0080810;
    private static final int BG_BOTTOM = 0xF0130E20;
    private static final int PANEL_TOP = 0xF21C1C2A;
    private static final int PANEL_BOTTOM = 0xF2101018;
    private static final int GOLD = 0xFFD86A;
    private static final int TEXT_MAIN = 0xE8E8F0;
    private static final int TEXT_DIM = 0xB6B6C8;

    private final RolePollScreen parent;
    private final PollRole role;

    /** 预排好的正文：小标题一行、正文若干行。 */
    private final List<Line> lines = new ArrayList<>();
    private float scroll;
    private Button voteButton;

    private record Line(FormattedCharSequence text, int color, boolean title) {
    }

    public RolePollDetailScreen(RolePollScreen parent, PollRole role) {
        super(Component.literal(role.name()));
        this.parent = parent;
        this.role = role;
    }

    private int panelX() {
        return (width - panelWidth()) / 2;
    }

    private int panelWidth() {
        return Math.min(560, width - 60);
    }

    private int bodyTop() {
        return 72;
    }

    private int bodyBottom() {
        return height - 40;
    }

    @Override
    protected void init() {
        super.init();
        buildLines();

        voteButton = Button.builder(voteLabel(), b -> {
            parent.toggle(role);
            b.setMessage(voteLabel());
        }).bounds(panelX(), height - 28, 110, 20).build();
        // 已结束／已确认／管理员都不给改票，按钮灰掉（不必点一下才知道）
        voteButton.active = parent.canEdit();
        addRenderableWidget(voteButton);

        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(panelX() + panelWidth() - 76, height - 28, 76, 20).build());
    }

    private Component voteLabel() {
        return Component.translatable(parent.isPicked(role)
                ? "screen.mozzarella.poll.unvote"
                : "screen.mozzarella.poll.vote");
    }

    /** 把描述与各栏排成行。宽度按面板算，换行交给 {@code Font#split}（它认 \n）。 */
    private void buildLines() {
        lines.clear();
        if (role.isJoint()) {
            // 绑定投稿：一条候选里装着好几份投稿，这里把每一份分开画（各自阵营 / 目标 / 描述 / 各栏），
            // 而不是拼成一串带"蘑菇大师：/牧羊人："前缀的文字。
            addBlock(null, role.description(), TEXT_DIM);
            for (PollRole.Member member : role.members()) {
                addTitle(Component.literal(member.name() + "（" + member.factionLabel() + "）"));
                addBlock(Component.translatable("screen.mozzarella.poll.field.goal"), member.goal(), TEXT_MAIN);
                addBlock(Component.translatable("screen.mozzarella.poll.field.description"),
                        member.description(), TEXT_MAIN);
                for (PollRole.Section section : member.sections()) {
                    addBlock(Component.translatable(section.titleKey()), section.text(), TEXT_DIM);
                }
            }
            return;
        }
        // 职业目标与职业描述各自带小标题：标题前由 addBlock 补空行，否则两段同色正文会糊成一片
        // （原来描述没有标题，接在目标正文后面，看起来就是一段没头没尾的字）。
        addBlock(Component.translatable("screen.mozzarella.poll.field.goal"), role.goal(), TEXT_MAIN);
        addBlock(Component.translatable("screen.mozzarella.poll.field.description"),
                role.description(), TEXT_MAIN);
        for (PollRole.Section section : role.sections()) {
            addBlock(Component.translatable(section.titleKey()), section.text(), TEXT_DIM);
        }
    }

    /** 只放一行小标题（绑定投稿里用来分隔每一份投稿，前面补空行）。 */
    private void addTitle(Component title) {
        if (!lines.isEmpty()) {
            lines.add(new Line(FormattedCharSequence.EMPTY, TEXT_MAIN, false));
        }
        for (FormattedCharSequence seq : font.split(title, panelWidth() - 24)) {
            lines.add(new Line(seq, GOLD, true));
        }
    }

    private void addBlock(Component title, String text, int color) {
        if (text == null || text.isBlank()) {
            return;
        }
        int wrap = panelWidth() - 24;
        if (title != null) {
            if (!lines.isEmpty()) {
                lines.add(new Line(FormattedCharSequence.EMPTY, color, false));
            }
            for (FormattedCharSequence seq : font.split(title, wrap)) {
                lines.add(new Line(seq, GOLD, true));
            }
        }
        for (FormattedCharSequence seq : font.split(Component.literal(text), wrap)) {
            lines.add(new Line(seq, color, false));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (float) scrollY * 12f;
        clampScroll();
        return true;
    }

    private void clampScroll() {
        float max = Math.max(0, lines.size() * 10f - (bodyBottom() - bodyTop()));
        scroll = Math.max(0, Math.min(scroll, max));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, BG_TOP, BG_BOTTOM);
        g.fillGradient(0, 0, width, 46, 0x40915BFF, 0x00000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // super.render 内部第一句就是 renderBackground，必须放最前面，否则背景会盖掉正文
        // （详见 RolePollScreen#render 的说明）
        super.render(g, mouseX, mouseY, partialTick);

        int x = panelX();
        int w = panelWidth();

        // 头部：职业名（渐变按表里写的来；绑定投稿按两份自己的职业颜色分段）+ 阵营 + 应援语
        int nameColor = RolePollScreen.readable(role.color());
        String name = role.name();
        int nameEnd;
        List<RolePollScreen.ColoredPart> nameParts = RolePollScreen.nameParts(role, false);
        if (nameParts.size() > 1) {
            nameEnd = RolePollScreen.drawParts(g, font, nameParts, x, 16,
                    RolePollScreen.JOINT_SEP, RolePollScreen.JOINT_SEP_COLOR, true);
        } else if (role.hasGradient()) {
            drawGradientText(g, name, x, 16, nameColor, RolePollScreen.readable(role.color2()));
            nameEnd = x + font.width(name);
        } else {
            g.drawString(font, name, x, 16, nameColor, true);
            nameEnd = x + font.width(name);
        }
        RolePollScreen.drawParts(g, font, RolePollScreen.factionParts(role), nameEnd + 8, 16,
                RolePollScreen.JOINT_SEP, RolePollScreen.JOINT_SEP_COLOR, false);
        if (RolePollScreen.showAuthor(role)) {
            String author = "@" + role.author();
            g.drawString(font, author, x + w - font.width(author), 16, 0x8C8CA0, false);
        }
        // 副标题放应援语：绑定投稿把每一份的都应援出来（右侧有"已投"标签时给它留位置）
        int cheerRoom = w - (parent.isPicked(role) ? 60 : 0);
        g.drawString(font, trim(role.cheerAll(), cheerRoom), x, 30, TEXT_DIM, false);
        if (parent.isPicked(role)) {
            String tag = Component.translatable("screen.mozzarella.poll.picked").getString();
            g.drawString(font, tag, x + w - font.width(tag), 30, GOLD, true);
        }
        g.fill(x, 46, x + w, 47, 0x40FFFFFF);

        // 正文
        int top = bodyTop();
        int bottom = bodyBottom();
        g.fillGradient(x, top - 4, x + w, bottom + 4, PANEL_TOP, PANEL_BOTTOM);
        g.renderOutline(x, top - 4, w, bottom - top + 8, 0x40FFFFFF);

        g.enableScissor(x + 2, top, x + w - 2, bottom);
        int y = top - (int) scroll;
        for (Line line : lines) {
            if (y + 10 >= top && y <= bottom) {
                g.drawString(font, line.text(), x + 12, y, line.color(), line.title());
            }
            y += 10;
        }
        g.disableScissor();

        renderScrollbar(g, x + w + 4, top, bottom);
    }

    private void renderScrollbar(GuiGraphics g, int x, int top, int bottom) {
        int total = lines.size() * 10;
        int viewport = bottom - top;
        if (total <= viewport) {
            return;
        }
        g.fill(x, top, x + 3, bottom, 0x40FFFFFF);
        int thumb = Math.max(20, (int) (viewport * (viewport / (float) total)));
        int travel = viewport - thumb;
        int thumbY = top + (int) (travel * (scroll / (float) (total - viewport)));
        g.fill(x, thumbY, x + 3, thumbY + thumb, 0xC0FFD86A);
    }

    private void drawGradientText(GuiGraphics g, String text, int x, int y, int from, int to) {
        int total = Math.max(1, text.length() - 1);
        int cursor = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            g.drawString(font, ch, cursor, y, RolePollScreen.lerpColor(from, to, i / (float) total), true);
            cursor += font.width(ch);
        }
    }

    /** 头部副标题放不下就截断——绑定投稿的应援语是两份连起来的。 */
    private String trim(String text, int maxWidth) {
        if (text == null || font.width(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        return font.plainSubstrByWidth(text, Math.max(4, maxWidth - font.width("…"))) + "…";
    }
}
