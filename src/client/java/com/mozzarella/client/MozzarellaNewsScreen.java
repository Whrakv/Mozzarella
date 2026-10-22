package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * 「更新公告」页面（用户 2026/10/2 第四次改版：回到 alpha.83 的"非全屏 + 半透明"结构，重排正文）。
 *
 * <p>结构照 {@code 1.14.0.0-alpha.83} 那一版：**面板居中、四周留边，游戏画面在旁边还看得见**，
 * 面板本身是半透明的奶白（能吃出后面模糊的画面），页面外不再铺满整屏。配色仍是浅色奶酪系。</p>
 *
 * <h3>左对齐（这一版的头等事）</h3>
 * <p><b>所有标题、伪标题、正文一律从同一个左边缘开始</b>（{@code contentL}）——层级只看两样东西：
 * 字号（{@code ##} 1.30× ＞ {@code ###} 1.15× ＞ {@code ####} 1.05× ＞ {@code #####} ＝ 正文 1.0×）
 * 与 {@code - } 项目符号的缩进（按 Markdown 里行首空格，每 2 个空格一级）。
 * 左侧色条与底色带都画在<b>文字左边的空白里/文字后面</b>，不会把字推右——上一版"左对齐不严格"
 * 就是因为色条占了缩进。</p>
 *
 * <h3>两个坑（这次都堵上了）</h3>
 * <ul>
 *   <li><b>底色带的 alpha</b>：上一版写的是 {@code accent | 0x1A000000}，而 accent 的 alpha 本来就是
 *       {@code 0xFF}，按位或之后<b>底色还是全不透明</b>，于是"底色色 = 标题色"的二级标题直接被
 *       同色底吃掉、看着像没渲染。现在统一走 {@link #alpha(int, int)} 显式给 alpha；</li>
 *   <li><b>字号缩放</b>：改成 {@code translate(x, y) + scale(s)} 再在原点画（不再用"把坐标除以倍率"那种
 *       写法），放大后不会有取整漂移。</li>
 * </ul>
 *
 * <h3>版式来源</h3>
 * <p>正文是 {@code assets/mozzarella/texts/update_logs.md}（由《更新公告 - 完整.md》机器转换而来）：
 * 大节之间留大空行、项目符号连排，所以"块与块之间的空行"渲染成稍大的间距、"符号之间"贴紧。</p>
 */
public class MozzarellaNewsScreen extends Screen {

    // ==================== 尺寸（照 alpha.83 的非全屏面板）====================

    private static final int MARGIN_X = 24;
    private static final int MARGIN_Y = 20;
    private static final int PAD = 16;
    /** 正文一行（1.0×）占的高度。 */
    private static final int LINE_H = 10;
    /** 正文字宽上限：再宽不好读，宽屏下把面板收窄。 */
    private static final int MAX_TEXT_WIDTH = 560;
    private static final int HEADER_H = 34;
    private static final int FADE_H = 10;

    // ==================== 颜色（浅色奶酪系 + 半透明）====================

    /** 面板底（半透明奶白，能透出后面模糊的画面）。 */
    private static final int PANEL_BG = 0xE9FFFDF6;
    private static final int PANEL_HEAD = 0xF2FFF3D6;
    private static final int PANEL_LINE = 0xFFD9BC7C;
    private static final int PANEL_TOP_LINE = 0x88FFFFFF;
    private static final int SHADOW = 0x40000000;

    /** 奶酪金：书签条、项目符号、药丸描边都用它。 */
    private static final int ACCENT = 0xFFE0A63C;
    private static final int ACCENT_DEEP = 0xFF8A6516;
    private static final int ACCENT_SOFT = 0x88C79A3E;
    private static final int ACCENT_FAINT = 0x44F0D9A0;

    private static final int T_TITLE = 0xFF7A4E12;
    private static final int T_BODY = 0xFF4A4034;
    private static final int T_BODY_SOFT = 0xFF5C5044;
    private static final int T_DIM = 0xFF7C6C52;
    private static final int T_MUTED = 0xFF9A8763;
    private static final int C_BOLD = 0xFF2A2118;
    private static final int C_SKILL = 0xFF1F6FB2;
    private static final int C_ITEM = 0xFF9A5B00;
    /** {@code <机制>}：游戏内是 light_purple（§d），浅底上压深一点才看得清。 */
    private static final int C_MECH = 0xFFB44FAF;
    private static final int C_CODE = 0xFF2F7D32;
    /** 标题末尾那个（花费／冷却／消耗…）：深绿；括号里深绿优先。 */
    private static final int C_COND = 0xFF2F6B3A;
    private static final int RULE_LINE = 0xFFE0CDA4;

    // ==================== 数据模型 ====================

    private enum Kind { H1, H2, H3, H4, H5, RULE, QUOTE, BULLET, TEXT }

    /** 解析出来的一块（还没折行）。 */
    private record Block(Kind kind, String text, int indent, boolean gapBefore) {
    }

    /**
     * 渲染后的一行。
     *
     * @param text    折行后的文本（自带行内样式）
     * @param indent  相对正文左边缘的缩进（<b>只由项目符号与 Markdown 缩进决定</b>）
     * @param color   文字色（横线行则是横线色）
     * @param scale   字号倍率
     * @param spread  这一行下面额外留的像素
     * @param bullet  项目符号画在哪（相对正文左边缘；&lt;0 = 不画）
     * @param band    整行铺的底色（0 = 不铺；alpha 已经算好）
     * @param bar     左侧竖色条（0 = 不画；画在文字左边的空白里）
     * @param accent  这一行所在大节的主色
     * @param rule    是不是一条横线（画 1px 矩形，不画字）
     */
    private record Line(FormattedCharSequence text, int indent, int color, float scale, int spread,
            int bullet, int band, int bar, int accent, boolean rule) {
    }

    // ==================== 状态 ====================

    private final List<Line> wrapped = new ArrayList<>();
    private int scroll;
    private int maxScroll;

    private int panelL;
    private int panelT;
    private int panelR;
    private int panelB;
    private int contentL;
    private int contentR;
    private int contentT;
    private int contentB;
    private int textWidth;
    private String header = "";

    public MozzarellaNewsScreen() {
        super(Component.translatable("screen.mozzarella.news.title"));
    }

    // ==================== 布局 ====================

    @Override
    protected void init() {
        int panelW = Math.min(this.width - MARGIN_X * 2, MAX_TEXT_WIDTH + PAD * 2 + 12);
        this.panelL = (this.width - panelW) / 2;
        this.panelR = this.panelL + panelW;
        this.panelT = MARGIN_Y;
        this.panelB = Math.max(this.panelT + 80, this.height - MARGIN_Y - 26);
        this.contentL = this.panelL + PAD;
        this.contentR = this.panelR - PAD;
        this.contentT = this.panelT + HEADER_H + 6;
        this.contentB = this.panelB - 8;
        this.textWidth = Math.max(80, this.contentR - this.contentL);

        this.scroll = 0;
        buildLines();

        // 关闭按钮：照 alpha.83 放在面板下方的中间（原版按钮，交互都交给它）
        int btnW = 90;
        addRenderableWidget(Button.builder(Component.translatable("gui.mozzarella.news.close"),
                b -> onClose())
                .bounds(this.width / 2 - btnW / 2, this.height - MARGIN_Y - 2, btnW, 16).build());
    }

    // ==================== 解析与排版 ====================

    private void buildLines() {
        wrapped.clear();

        List<Block> blocks = new ArrayList<>();
        boolean gap = false;
        boolean first = true;
        for (String raw : MozzarellaNews.lines()) {
            String trimmed = raw.strip();
            if (trimmed.isEmpty()) {
                gap = true;
                continue;
            }
            int indent = indentOf(raw);
            if (trimmed.equals("---") || trimmed.equals("____")) {
                blocks.add(new Block(Kind.RULE, "", indent, gap));
                gap = false;
                continue;
            }
            if (trimmed.startsWith(">")) {
                blocks.add(new Block(Kind.QUOTE, trimmed.substring(1).strip(), indent, gap));
                gap = false;
                continue;
            }
            int hashes = headingLevel(trimmed);
            if (hashes > 0) {
                String text = trimmed.substring(hashes).strip();
                if (hashes == 1 && first) {
                    header = stripVersion(text);        // 页眉不再重复版本号（页眉自己带）
                    first = false;
                    gap = false;
                    continue;
                }
                first = false;
                blocks.add(new Block(switch (hashes) {
                    case 1 -> Kind.H1;
                    case 2 -> Kind.H2;
                    case 3 -> Kind.H3;
                    case 4 -> Kind.H4;
                    default -> Kind.H5;
                }, text, indent, gap));
                gap = false;
                continue;
            }
            first = false;
            blocks.add(trimmed.startsWith("- ")
                    ? new Block(Kind.BULLET, trimmed.substring(2).strip(), indent, gap)
                    : new Block(Kind.TEXT, trimmed, indent, gap));
            gap = false;
        }
        if (header.isEmpty()) {
            header = stripVersion(this.title.getString());
        }

        boolean firstBlock = true;
        int accent = ACCENT_DEEP;
        for (Block block : blocks) {
            if (block.kind() == Kind.H2) {
                accent = sectionAccent(block.text());
            } else if (block.kind() == Kind.H1) {
                accent = ACCENT_DEEP;
            }
            emit(block, firstBlock, accent);
            firstBlock = false;
        }
        measure();
    }

    /**
     * 大节主色：按关键字给，不写死行号。
     * <p>浅底上要用"深色系"才看得清；注意 {@code 非战斗调整} 里也含"战斗"，所以要先判它。
     */
    private static int sectionAccent(String title) {
        if (title.contains("\u975e\u6218\u6597")) {
            return 0xFF2B6CB0;
        }
        if (title.contains("\u6218\u6597") || title.contains("\u8c03\u6574")) {
            return 0xFFC25E12;
        }
        if (title.contains("\u4fee\u590d")) {
            return 0xFF1E8074;
        }
        if (title.contains("\u58f0\u660e") || title.contains("\u9644\u6ce8")) {
            return 0xFF6B7280;
        }
        if (title.contains("\u65b0\u589e")) {
            return 0xFF3E8E41;
        }
        return ACCENT_DEEP;
    }

    /** 页眉标题里那个" - 2.0.0"／"（2.0.0）"／"v2.0.0-beta.1"尾巴去掉（页眉自己带版本号）。 */
    private static String stripVersion(String text) {
        String out = text;
        for (String pat : new String[] {
                "\\s*[-\u2014\u2013]\\s*v?\\d+(\\.\\d+)*([-.][0-9A-Za-z.]+)?\\s*$",
                "\\s*[\uff08(]\\s*v?\\d+(\\.\\d+)*([-.][0-9A-Za-z.]+)?\\s*[\uff09)]\\s*$",
                "\\s+v?\\d+\\.\\d+(\\.\\d+)*([-.][0-9A-Za-z.]+)?\\s*$" }) {
            out = out.replaceAll(pat, "");
        }
        return out.strip();
    }

    private void emit(Block block, boolean firstBlock, int accent) {
        int before = firstBlock ? 0 : switch (block.kind()) {
            case H2 -> 22;
            case H3 -> 16;
            case H4 -> 14;
            case H5 -> 8;
            case RULE -> 10;
            case QUOTE -> 4;
            case BULLET -> block.gapBefore() ? 7 : 2;
            case TEXT -> block.gapBefore() ? 8 : 3;
            case H1 -> 12;
        };
        int after = switch (block.kind()) {
            case H2 -> 7;
            case H3 -> 5;
            case H4 -> 4;
            case H5 -> 3;
            case RULE -> 7;
            default -> 0;
        };
        if (before > 0) {
            wrapped.add(spacer(before));
        }
        switch (block.kind()) {
            // 所有标题都从 contentL 起步（indent 只跟 Markdown 缩进走）——左对齐靠这一条
            case RULE -> wrapped.add(rule(RULE_LINE, after));
            case H2 -> {
                addWrapped(heading(block.text(), accent), accent, 1.30f, block.indent(), after,
                        -1, alpha(accent, 0x1E), accent, accent);
                wrapped.add(rule(alpha(accent, 0x66), after));
            }
            case H3 -> addWrapped(heading(block.text(), T_BODY_SOFT), T_BODY_SOFT, 1.15f,
                    block.indent(), after, -1, 0, accent, accent);
            case H4 -> addWrapped(heading(block.text(), T_BODY), T_BODY, 1.05f, block.indent(), after,
                    -1, alpha(accent, 0x14), accent, accent);
            case H5 -> addWrapped(heading(block.text(), T_DIM), T_DIM, 1.0f, block.indent(), after,
                    -1, 0, 0, accent);
            case H1 -> addWrapped(heading(block.text(), T_TITLE), T_TITLE, 1.25f, block.indent(), after,
                    -1, 0, 0, accent);
            case QUOTE -> addWrapped(inline(block.text(), T_DIM), T_DIM, 1f, block.indent() + 6,
                    after, -1, 0, accent, accent);
            case BULLET -> addWrapped(inline(block.text(), T_BODY), T_BODY, 1f,
                    block.indent() + BULLET_W, after, block.indent(), 0, 0, accent);
            default -> addWrapped(inline(block.text(), T_BODY), T_BODY, 1f, block.indent(), after,
                    -1, 0, 0, accent);
        }
    }

    /** 项目符号「• 」占的横向空间（文字从符号右边开始）。 */
    private static final int BULLET_W = 7;

    private static int indentOf(String raw) {
        int spaces = 0;
        while (spaces < raw.length() && raw.charAt(spaces) == ' ') {
            spaces++;
        }
        return Math.min(4, spaces / 2) * 9;
    }

    private static int headingLevel(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == '#') {
            n++;
        }
        if (n == 0 || n > 5 || n >= line.length() || line.charAt(n) != ' ') {
            return 0;
        }
        return n;
    }

    /** 显式给 alpha（{@code accent | 0x1A000000} 那种写法在 accent 自带 0xFF 时是无效的）。 */
    private static int alpha(int color, int a) {
        return (a << 24) | (color & 0xFFFFFF);
    }

    private Line spacer(int px) {
        return new Line(Component.empty().getVisualOrderText(), 0, T_BODY, 1f, px - LINE_H, -1, 0, 0,
                ACCENT_DEEP, false);
    }

    /** 一条横线：只占 2px 高，间距靠 spread。 */
    private Line rule(int color, int spread) {
        return new Line(Component.empty().getVisualOrderText(), 0, color, 1f, spread + LINE_H - 2, -1,
                0, 0, ACCENT_DEEP, true);
    }

    private void addWrapped(MutableComponent text, int color, float scale, int indent, int after,
            int bullet, int band, int bar, int accent) {
        int usable = Math.max(24, (int) (textWidth / scale) - indent);
        List<FormattedCharSequence> chunks = this.font.split(text, usable);
        if (chunks.isEmpty()) {
            wrapped.add(new Line(Component.empty().getVisualOrderText(), indent, color, scale, after,
                    bullet, band, bar, accent, false));
            return;
        }
        for (int i = 0; i < chunks.size(); i++) {
            boolean first = i == 0;
            boolean last = i == chunks.size() - 1;
            wrapped.add(new Line(chunks.get(i), indent, color, scale, last ? after : 0,
                    first ? bullet : -1, band, bar, accent, false));
        }
    }

    // ==================== 行内样式 ====================

    /** 标题行：末尾那个（花费／冷却／消耗…）整段深绿，<b>括号里深绿优先</b>。 */
    private static MutableComponent heading(String raw, int headColor) {
        String text = raw.strip();
        int open = text.lastIndexOf('\uff08');
        if (open > 0 && text.endsWith("\uff09")) {
            MutableComponent out = inline(text.substring(0, open), headColor);
            out.append(Component.literal(text.substring(open)).withColor(C_COND));
            return out;
        }
        return inline(text, headColor);
    }

    /**
     * 把一行文字里的 {@code **粗体**}、{@code `代码`}、{@code 【技能】}、{@code 「物品」}、
     * {@code <机制>} 上色。<b>只加颜色、不改字</b>（只有 {@code **} 与反引号会被去掉）。
     *
     * <p>两条"别误伤"的规矩（用户 2026/10/2）：
     * <ul>
     *   <li>{@code 【…】} 里面套的 {@code 「…」} 不单独上物品色——像【幻世「The World」】，
     *       里面的引号只是名字的一部分；【…】整段已经按技能色画完了；</li>
     *   <li>内容是<b>纯英文/数字</b>的 {@code 「…」} 不算物品（本模组的物品名都是中文）。</li>
     * </ul>
     */
    private static MutableComponent inline(String text, int baseColor) {
        // 用户 2026/10/3：公告正文也走一遍配置占位符（${字段} / ${snip:名字}），
        // 这样"红富士大小 x 倍、喂食距离 y 格"这类数字跟着配置现算，不用改公告文本。
        text = com.mozzarella.config.ConfigText.fill(text);
        MutableComponent out = Component.empty();
        StringBuilder plain = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            if (text.startsWith("**", i)) {
                int end = text.indexOf("**", i + 2);
                if (end > i) {
                    flush(out, plain, baseColor);
                    out.append(Component.literal(text.substring(i + 2, end)).withColor(C_BOLD));
                    i = end + 2;
                    continue;
                }
            }
            char c = text.charAt(i);
            if (c == '`' || c == '\u3010' || c == '\u300c' || c == '<') {
                char close = c == '`' ? '`' : c == '\u3010' ? '\u3011' : c == '\u300c' ? '\u300d' : '>';
                int end = text.indexOf(close, i + 1);
                // 尖括号只在短词上生效（<飘浮>），免得把 "1 < 2" 这种也吃掉
                boolean ok = end > i && (c != '<' || end - i <= 12);
                if (ok && c == '\u300c' && !hasHan(text.substring(i + 1, end))) {
                    ok = false;                        // 纯英文的「…」是名字的一部分，不是物品
                }
                if (ok) {
                    int color = c == '`' ? C_CODE : c == '\u3010' ? C_SKILL : c == '\u300c' ? C_ITEM : C_MECH;
                    String piece = c == '`' ? text.substring(i + 1, end) : text.substring(i, end + 1);
                    flush(out, plain, baseColor);
                    out.append(Component.literal(piece).withColor(color));
                    i = end + 1;
                    continue;
                }
            }
            plain.append(c);
            i++;
        }
        flush(out, plain, baseColor);
        return out;
    }

    /** 里面有没有汉字（判断「…」算不算物品名）。 */
    private static boolean hasHan(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u4e00' && c <= '\u9fff') {
                return true;
            }
        }
        return false;
    }

    private static void flush(MutableComponent out, StringBuilder plain, int color) {
        if (plain.length() == 0) {
            return;
        }
        out.append(Component.literal(plain.toString()).withColor(color));
        plain.setLength(0);
    }

    // ==================== 滚动 ====================

    private void measure() {
        int avail = contentB - contentT;
        int h = 0;
        int s = wrapped.size();
        while (s > 0) {
            Line line = wrapped.get(s - 1);
            int lh = Math.max(1, lineHeight(line) + line.spread());
            if (h + lh > avail) {
                break;
            }
            h += lh;
            s--;
        }
        this.maxScroll = s;
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
    }

    private void scrollBy(int delta) {
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll + delta));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollBy(scrollY > 0 ? -3 : 3);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        switch (keyCode) {
            case 265 -> scrollBy(-1);                                 // ↑
            case 264 -> scrollBy(1);                                  // ↓
            case 266 -> scrollBy(-(contentB - contentT) / LINE_H);     // PageUp
            case 267 -> scrollBy((contentB - contentT) / LINE_H);      // PageDown
            case 268 -> scroll = 0;                                   // Home
            case 269 -> scroll = maxScroll;                           // End
            default -> {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        }
        return true;
    }

    // ==================== 绘制 ====================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);   // 原版背景（模糊 + 压暗）+ 关闭按钮
        measure();

        panel(graphics);
        header(graphics);
        body(graphics);
        fades(graphics);
        hint(graphics);
    }

    /** 面板：投影 + 半透明奶白底 + 页眉色带 + 金描边（四角留 1px 倒角）。 */
    private void panel(GuiGraphics g) {
        g.fill(panelL - 3, panelT - 3, panelR + 3, panelB + 3, SHADOW);
        g.fill(panelL, panelT, panelR, panelB, PANEL_BG);
        g.fill(panelL + 1, panelT + 1, panelR - 1, panelT + HEADER_H, PANEL_HEAD);
        edge(g, panelL, panelT, panelR, panelB, PANEL_LINE);
        g.fill(panelL + 1, panelT + 1, panelR - 1, panelT + 2, PANEL_TOP_LINE);
    }

    /** 描边（四角各留 1px）。 */
    private static void edge(GuiGraphics g, int l, int t, int r, int b, int color) {
        g.fill(l + 1, t, r - 1, t + 1, color);
        g.fill(l + 1, b - 1, r - 1, b, color);
        g.fill(l, t + 1, l + 1, b - 1, color);
        g.fill(r - 1, t + 1, r, b - 1, color);
    }

    /** 页眉：金书签条 + 标题（左对齐）+ 版本药丸 + 底下一条渐淡的金线。 */
    private void header(GuiGraphics g) {
        g.fill(panelL + PAD, panelT + 9, panelL + PAD + 3, panelT + HEADER_H - 9, ACCENT);
        g.fill(panelL + PAD, panelT + 9, panelL + PAD + 3, panelT + 16, 0xFFF2C86A);

        float scale = titleScale();
        scaled(g, Component.literal(header).withColor(T_TITLE).getVisualOrderText(),
                panelL + PAD + 11, panelT + 11, T_TITLE, scale);

        String version = Component.translatable("screen.mozzarella.news.version",
                MozzarellaNews.version()).getString();
        int tw = this.font.width(version);
        int chipR = panelR - PAD;
        int chipL = chipR - tw - 16;
        int chipT = panelT + 11;
        int chipB = chipT + 15;
        g.fill(chipL, chipT, chipR, chipB, ACCENT_FAINT);
        edge(g, chipL, chipT, chipR, chipB, ACCENT_SOFT);
        g.drawString(this.font, version, chipL + 8, chipT + 4, ACCENT_DEEP, false);

        int y = panelT + HEADER_H - 1;
        int seg = Math.max(1, (panelR - panelL) / 6);
        for (int i = 0; i < 6; i++) {
            int a = i == 0 || i == 5 ? 0x33 : i == 1 || i == 4 ? 0x88 : 0xFF;
            g.fill(panelL + i * seg, y, i == 5 ? panelR : panelL + (i + 1) * seg, y + 1,
                    (a << 24) | (ACCENT & 0xFFFFFF));
        }
    }

    /** 标题字号：默认 1.5×，窄面板上缩到不撞版本药丸为止（最小 1.1×）。 */
    private float titleScale() {
        String version = Component.translatable("screen.mozzarella.news.version",
                MozzarellaNews.version()).getString();
        int room = (panelR - PAD) - this.font.width(version) - 16 - 8 - (panelL + PAD + 11);
        int need = this.font.width(header);
        float scale = 1.5f;
        while (scale > 1.1f && need * scale > room) {
            scale -= 0.05f;
        }
        return scale;
    }

    /** 正文。 */
    private void body(GuiGraphics g) {
        int y = contentT;
        for (int i = scroll; i < wrapped.size(); i++) {
            Line line = wrapped.get(i);
            int lineH = Math.max(1, lineHeight(line) + line.spread());
            if (i > scroll && y + lineH > contentB + 2) {
                break;
            }
            if (line.rule()) {
                g.fill(contentL, y, contentR, y + 1, line.color());
                y += lineH;
                continue;
            }
            int lx = contentL + line.indent();
            if (line.band() != 0) {
                g.fill(contentL - 7, y - 2, contentR + 5, y + lineHeight(line) - 1, line.band());
            }
            if (line.bullet() >= 0) {
                g.fill(contentL + line.bullet() + 1, y + 4, contentL + line.bullet() + 4, y + 7,
                        line.accent());
            }
            if (line.bar() != 0) {
                // 竖色条画在文字左边的空白里（contentL 左侧还有 PAD=16 的余量），不占缩进
                g.fill(lx - 9, y - 1, lx - 7, y + lineHeight(line) - 2, line.bar());
            }
            scaled(g, line.text(), lx, y, line.color(), line.scale());
            y += lineH;
        }
    }

    /** 正文区上下的淡出：只有"上面/下面还有内容"时才压。 */
    private void fades(GuiGraphics g) {
        int base = PANEL_BG & 0xFFFFFF;
        boolean top = scroll > 0;
        boolean bottom = scroll < maxScroll;
        for (int i = 0; i < FADE_H; i++) {
            int a = 0xC0 * (FADE_H - i) / FADE_H;
            if (top) {
                g.fill(contentL - 7, contentT + i, contentR + 5, contentT + i + 1, (a << 24) | base);
            }
            if (bottom) {
                int j = FADE_H - 1 - i;
                g.fill(contentL - 7, contentB - 1 - j, contentR + 5, contentB - j,
                        (a << 24) | base);
            }
        }
    }

    /** 面板下方左边那行操作提示。 */
    private void hint(GuiGraphics g) {
        String text = Component.translatable("screen.mozzarella.news.hint").getString();
        g.drawString(this.font, text, panelL, panelB + 8, 0x66FFFFFF, true);
    }

    private static int lineHeight(Line line) {
        if (line.rule()) {
            return 2;
        }
        return Math.round(LINE_H * line.scale()) + (line.scale() > 1.1f ? 3 : 0);
    }

    /** 按倍率放大绘制：先平移到落点再缩放，在原点画（不靠"坐标除以倍率"那套）。 */
    private void scaled(GuiGraphics graphics, FormattedCharSequence text, int x, int y, int color,
            float scale) {
        if (scale == 1f) {
            graphics.drawString(this.font, text, x, y, color, false);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0f);
        graphics.pose().scale(scale, scale, 1f);
        graphics.drawString(this.font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
