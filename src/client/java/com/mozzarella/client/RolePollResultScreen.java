package com.mozzarella.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.mozzarella.poll.PollBallot;
import com.mozzarella.poll.PollRole;
import com.mozzarella.poll.RolePollManager;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * 投票结果面板：按票数排行，下面跟每个选项的得票；<b>投票管理员</b>还会看到"谁投的"。
 *
 * <p>数据就是 {@link RolePollScreen} 手里那份（服务端已经按可见性裁过），所以这里不额外发包；
 * 界面开着时父界面收到的战况更新会通过 {@link #applyToParent} 转进来，票数照跳。</p>
 */
@Environment(EnvType.CLIENT)
public class RolePollResultScreen extends Screen {

    private static final int BG_TOP = 0xF0080810;
    private static final int BG_BOTTOM = 0xF0130E20;
    private static final int PANEL_TOP = 0xF21C1C2A;
    private static final int PANEL_BOTTOM = 0xF2101018;
    private static final int GOLD = 0xFFD86A;
    private static final int TEXT_MAIN = 0xE8E8F0;
    private static final int TEXT_DIM = 0xB6B6C8;
    private static final int TEXT_FAINT = 0x8C8CA0;

    private final RolePollScreen parent;
    private final List<Line> lines = new ArrayList<>();
    private float scroll;

    private record Line(FormattedCharSequence text, int color, boolean bold) {
    }

    public RolePollResultScreen(RolePollScreen parent) {
        super(Component.translatable("screen.mozzarella.poll.result.title"));
        this.parent = parent;
    }

    /** 父界面收到新战况时转发进来（见 MozzarellaClient）。 */
    public void applyToParent(com.mozzarella.network.RolePollSyncPayload data) {
        parent.apply(data);
        buildLines();
    }

    private int panelX() {
        return (width - panelWidth()) / 2;
    }

    private int panelWidth() {
        return Math.min(560, width - 60);
    }

    @Override
    protected void init() {
        super.init();
        buildLines();
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(panelX() + panelWidth() / 2 - 38, height - 28, 76, 20).build());
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 排行 + 每个选项的投票玩家名。 */
    private void buildLines() {
        lines.clear();
        int wrap = panelWidth() - 24;

        if (!parent.isShowCounts()) {
            add(Component.translatable("screen.mozzarella.poll.result.hidden"), TEXT_FAINT, false, wrap);
            return;
        }

        List<PollRole> ranked = new ArrayList<>(PollBallot.candidates());
        java.text.Collator collator = java.text.Collator.getInstance(Locale.CHINA);
        ranked.sort(Comparator.comparingInt((PollRole r) -> -votesOf(r.key()))
                .thenComparing(PollRole::name, collator));

        int rank = 0;
        int shown = 0;
        for (PollRole role : ranked) {
            int votes = votesOf(role.key());
            if (votes <= 0) {
                continue;
            }
            rank++;
            shown++;
            add(Component.literal("§e#" + rank + " §f" + role.name() + " §7" + votes + " §8票"),
                    TEXT_MAIN, true, wrap);
            List<String> who = parent.votersOf(role.key());
            if (!who.isEmpty()) {
                add(Component.literal("§8" + String.join("§7, §8", who)), TEXT_DIM, false, wrap);
            }
        }
        if (shown == 0) {
            add(Component.translatable("screen.mozzarella.poll.result.empty"), TEXT_FAINT, false, wrap);
        } else if (!parent.isAdmin()) {
            add(Component.translatable("screen.mozzarella.poll.result.no_voters"), TEXT_FAINT, false, wrap);
        }
    }

    private int votesOf(String key) {
        return parent.votesOf(key);
    }

    private void add(Component text, int color, boolean bold, int wrap) {
        for (FormattedCharSequence seq : font.split(text, wrap)) {
            lines.add(new Line(seq, color, bold));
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

    private int bodyTop() {
        return 56;
    }

    private int bodyBottom() {
        return height - 40;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, BG_TOP, BG_BOTTOM);
        g.fillGradient(0, 0, width, 46, 0x40915BFF, 0x00000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // super.render 内部第一句就是 renderBackground，必须放最前面，否则背景会盖掉正文
        super.render(g, mouseX, mouseY, partialTick);

        int x = panelX();
        int w = panelWidth();
        String title = Component.translatable("screen.mozzarella.poll.result.title").getString();
        g.drawString(font, title, width / 2 - font.width(title) / 2, 16, GOLD, true);
        String sub = Component.translatable("screen.mozzarella.poll.result.subtitle",
                parent.voterCount(), RolePollManager.maxVotes()).getString();
        g.drawString(font, sub, width / 2 - font.width(sub) / 2, 30, TEXT_DIM, false);
        g.fill(x, 46, x + w, 47, 0x40FFFFFF);

        int top = bodyTop();
        int bottom = bodyBottom();
        g.fillGradient(x, top - 4, x + w, bottom + 4, PANEL_TOP, PANEL_BOTTOM);
        g.renderOutline(x, top - 4, w, bottom - top + 8, 0x40FFFFFF);

        g.enableScissor(x + 2, top, x + w - 2, bottom);
        int y = top - (int) scroll;
        for (Line line : lines) {
            if (y + 10 >= top && y <= bottom) {
                g.drawString(font, line.text(), x + 12, y, line.color(), line.bold());
            }
            y += 10;
        }
        g.disableScissor();
    }
}
