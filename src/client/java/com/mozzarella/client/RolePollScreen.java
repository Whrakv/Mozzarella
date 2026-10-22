package com.mozzarella.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mozzarella.network.RolePollSyncPayload;
import com.mozzarella.network.SubmitRolePollPayload;
import com.mozzarella.poll.PollBallot;
import com.mozzarella.poll.PollFaction;
import com.mozzarella.poll.PollRole;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 局外职业投票界面：《职业设计文档》里的全部投稿，每人可投的票数由候选数决定
 * （候选数的四分之一再加一，见 {@code RolePollManager#maxVotes()}），纯统计。
 *
 * <p>没用 {@code ObjectSelectionList}（对局内投票那套用的就是它）——那套列表的行高、底色、
 * 选中框都被原版写死，做不出卡片、渐变名和票数条。这里自己画：滚动、裁剪、点击命中全部手写。</p>
 *
 * <p>左键卡片投票 / 取消，右键或点"详情"看投稿全文（{@link RolePollDetailScreen}）。
 * 票在服务端存盘，进来时预勾上次的选择；改完点"提交"或直接关窗覆盖自己那几票。</p>
 *
 * <p>普通玩家<b>看不到票数</b>（服务端根本不发，见 {@code RolePollSyncPayload}），
 * 界面这边相应地不画票数列、不画排名，「按票数排序」按钮也灰掉（可切换的只有名称序）。</p>
 */
@Environment(EnvType.CLIENT)
public class RolePollScreen extends Screen {

    // —— 配色：卡片要足够暗、文字要足够亮，否则在紫色底上糊成一片 ——
    private static final int BG_TOP = 0xF0080810;
    private static final int BG_BOTTOM = 0xF0130E20;
    private static final int PANEL_TOP = 0xF21C1C2A;
    private static final int PANEL_BOTTOM = 0xF2101018;
    private static final int GOLD = 0xFFD86A;
    private static final int TEXT_MAIN = 0xE8E8F0;
    private static final int TEXT_DIM = 0xB6B6C8;
    private static final int TEXT_FAINT = 0x8C8CA0;
    private static final int[] MEDALS = {0xFFD700, 0xC8D0D8, 0xCD7F32};

    private static final int CARD_H = 38;
    private static final int CARD_GAP = 5;

    // —— 数据 ——
    private final LinkedHashSet<String> picks = new LinkedHashSet<>();
    private final Map<String, Integer> tallies = new HashMap<>();
    /** 每个选项的投票玩家名；只有投票管理员拿得到，其它人是空表。 */
    private final Map<String, List<String>> voterNames = new HashMap<>();
    private final List<String> topThree = new ArrayList<>();
    private boolean showCounts;
    private int voters;
    /** 本轮投票是否已被管理员结束。 */
    private boolean ended;
    /** 本人是否已确认（确认后不能再改票）。 */
    private boolean confirmed;
    /** 本人是不是投票管理员（管理员不能投票）。 */
    private boolean admin;

    // —— 视图状态 ——
    private final List<PollRole> visible = new ArrayList<>();
    private PollFaction filter;
    private SortMode sortMode = SortMode.NAME;
    private String search = "";
    private float scroll;
    private long warnUntil;
    /** 底部警告行这次要显示的原因（null = 显示常规提示）。 */
    private Component warnText;
    private boolean dirty;

    /** 卡片列表的排序方式：默认按名称，票数序在看不到票数时不可用。 */
    private enum SortMode {
        NAME, VOTES
    }

    /** 中文名排序用：按拼音而不是 UTF-16 码位。 */
    private static final java.text.Collator NAME_COLLATOR = java.text.Collator.getInstance(Locale.CHINA);

    private EditBox searchBox;
    private Button submitButton;
    private Button sortButton;
    private Button resultButton;

    public RolePollScreen(RolePollSyncPayload data) {
        super(Component.translatable("screen.mozzarella.poll.title"));
        apply(data);
    }

    /** 收到新战况：票数实时刷新，但<b>不</b>覆盖玩家正在改的勾选。 */
    public void apply(RolePollSyncPayload data) {
        showCounts = data.showCounts();
        voters = data.voters();
        ended = data.ended();
        confirmed = data.myConfirmed();
        admin = data.admin();
        // 票数不可见时票数序没有意义：跌落回名称序（按钮仍在，但灰掉）
        if (!showCounts && sortMode == SortMode.VOTES) {
            sortMode = SortMode.NAME;
        }
        tallies.clear();
        for (RolePollSyncPayload.Entry e : data.tallies()) {
            tallies.put(e.key(), e.count());
        }
        voterNames.clear();
        for (RolePollSyncPayload.Voters v : data.votersByKey()) {
            voterNames.put(v.key(), v.names());
        }
        if (!dirty) {
            picks.clear();
            picks.addAll(data.myPicks());
        }
        recomputeTopThree();
        rebuildVisible();
        if (sortButton != null) {
            sortButton.setMessage(sortLabel());
            sortButton.active = showCounts;
        }
        if (submitButton != null) {
            submitButton.setMessage(submitLabel());
            submitButton.active = canEdit();
        }
    }

    /** 现在还能不能改票：投票没结束、本人没确认、本人不是管理员。 */
    public boolean canEdit() {
        return !ended && !confirmed && !admin;
    }

    /** 本轮投票是否已被管理员结束。 */
    public boolean isEnded() {
        return ended;
    }

    /** 本人已确认的票（给结果面板与详情页看）。 */
    public boolean isConfirmed() {
        return confirmed;
    }

    /** 某个选项的投票玩家名（只有投票管理员拿得到；其它人拿到的表是空的）。 */
    public List<String> votersOf(String key) {
        return voterNames.getOrDefault(key, List.of());
    }

    /** 战况是否可见（结果面板是否给看）。 */
    public boolean isShowCounts() {
        return showCounts;
    }

    private void recomputeTopThree() {
        topThree.clear();
        tallies.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(3)
                .forEach(e -> topThree.add(e.getKey()));
    }

    // ==================== 布局 ====================

    private int listTop() {
        return 78;
    }

    private int listBottom() {
        // 底部留两行：提示文字一行、按钮一行
        return height - 52;
    }

    private int cardWidth() {
        return Math.min(560, width - 60);
    }

    private int cardX() {
        return (width - cardWidth()) / 2;
    }

    @Override
    protected void init() {
        super.init();
        int tabY = 52;
        int x = cardX();
        addRenderableWidget(new TabButton(x, tabY, 40, 18,
                Component.translatable("screen.mozzarella.poll.faction.all"), 0xC8C8D8, null));
        x += 44;
        // 名单缩小后大半阵营是空的，空标签点了只会显示"没有匹配"，索性不画
        // （判据与筛选一致：绑定投稿算进它各份投稿的阵营里，见 PollRole#inFaction）
        for (PollFaction f : PollFaction.values()) {
            if (PollBallot.candidates().stream().noneMatch(r -> r.inFaction(f))) {
                continue;
            }
            Component label = Component.translatable(f.shortTranslationKey());
            int w = font.width(label) + 12;
            addRenderableWidget(new TabButton(x, tabY, w, 18, label, f.color, f));
            x += w + 4;
        }

        // 搜索框吃掉筛选标签右边剩下的宽度：窄窗口下宁可框小一点，也别和标签叠在一起
        int right = cardX() + cardWidth();
        int searchW = Math.max(56, Math.min(110, right - x - 4));
        searchBox = new EditBox(font, right - searchW, tabY, searchW, 18,
                Component.translatable("screen.mozzarella.poll.search"));
        searchBox.setHint(Component.translatable("screen.mozzarella.poll.search")
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        searchBox.setMaxLength(32);
        searchBox.setResponder(text -> {
            search = text.toLowerCase(Locale.ROOT);
            scroll = 0;
            rebuildVisible();
        });
        searchBox.setValue(search);
        addRenderableWidget(searchBox);

        // 排序按钮常驻：名称序 ↔ 票数序；看不到票数时票数序灰掉（"无法使用"而不是"没这个功能"）
        sortButton = Button.builder(sortLabel(), b -> {
            sortMode = sortMode == SortMode.NAME ? SortMode.VOTES : SortMode.NAME;
            if (!showCounts) {
                sortMode = SortMode.NAME;
            }
            b.setMessage(sortLabel());
            rebuildVisible();
        }).bounds(cardX(), height - 30, 96, 20).build();
        sortButton.active = showCounts;
        addRenderableWidget(sortButton);

        // 「结果」入口：只有看得到票数时可用（结果面板里管理员还能看到谁投的）
        resultButton = Button.builder(Component.translatable("screen.mozzarella.poll.result"),
                b -> minecraft.setScreen(new RolePollResultScreen(this)))
                .bounds(cardX() + 100, height - 30, 76, 20).build();
        resultButton.active = showCounts;
        addRenderableWidget(resultButton);

        submitButton = Button.builder(submitLabel(), b -> requestSubmit())
                .bounds(cardX() + cardWidth() - 190, height - 30, 110, 20).build();
        submitButton.active = canEdit();
        addRenderableWidget(submitButton);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(cardX() + cardWidth() - 76, height - 30, 76, 20).build());

        rebuildVisible();
    }

    private Component sortLabel() {
        return Component.translatable(sortMode == SortMode.VOTES
                ? "screen.mozzarella.poll.sort.votes"
                : "screen.mozzarella.poll.sort.name");
    }

    private Component submitLabel() {
        if (confirmed) {
            return Component.translatable("screen.mozzarella.poll.submitted");
        }
        if (ended) {
            return Component.translatable("screen.mozzarella.poll.ended");
        }
        if (admin) {
            return Component.translatable("screen.mozzarella.poll.admin");
        }
        return Component.translatable(dirty
                ? "screen.mozzarella.poll.submit_dirty"
                : "screen.mozzarella.poll.submit");
    }

    /** 按当前筛选 / 搜索 / 排序重建可见列表。 */
    private void rebuildVisible() {
        visible.clear();
        for (PollRole role : PollBallot.candidates()) {
            // 绑定投稿按各份投稿的阵营归类：平民与杀手方中立两个标签都能筛到它
            if (!role.inFaction(filter)) {
                continue;
            }
            if (!search.isEmpty() && !matches(role)) {
                continue;
            }
            visible.add(role);
        }
        if (sortMode == SortMode.VOTES && showCounts) {
            // 票数降序；同票按名称，再同名则回落到名单顺序，免得每次刷新都乱跳
            visible.sort(Comparator.comparingInt((PollRole r) -> -votesOf(r.key()))
                    .thenComparing(role -> role.name(), NAME_COLLATOR)
                    .thenComparingInt(role -> PollBallot.candidates().indexOf(role)));
        } else {
            // 默认：按名称（中文走 Collator，拼音序而不是码位序）
            visible.sort(Comparator.comparing((PollRole r) -> r.name(), NAME_COLLATOR)
                    .thenComparingInt(role -> PollBallot.candidates().indexOf(role)));
        }
        clampScroll();
    }

    private boolean matches(PollRole role) {
        // 制作人藏起来时也不能拿来搜——否则搜个名字就能反推出是谁的投稿
        if (role.name().toLowerCase(Locale.ROOT).contains(search)
                || role.key().toLowerCase(Locale.ROOT).contains(search)
                || (showAuthor(role) && role.author().toLowerCase(Locale.ROOT).contains(search))
                || role.goal().toLowerCase(Locale.ROOT).contains(search)
                || role.cheer().toLowerCase(Locale.ROOT).contains(search)
                || role.description().toLowerCase(Locale.ROOT).contains(search)) {
            return true;
        }
        // 绑定投稿：每一份的名称 / 阵营名 / 目标 / 应援语 / 描述都参与搜索
        for (PollRole.Member member : role.members()) {
            if (member.name().toLowerCase(Locale.ROOT).contains(search)
                    || member.factionLabel().toLowerCase(Locale.ROOT).contains(search)
                    || member.goal().toLowerCase(Locale.ROOT).contains(search)
                    || member.cheer().toLowerCase(Locale.ROOT).contains(search)
                    || member.description().toLowerCase(Locale.ROOT).contains(search)) {
                return true;
            }
        }
        return false;
    }

    /** 这份投稿要不要画制作人：配置开着、且它本来就填了作者。 */
    static boolean showAuthor(PollRole role) {
        return com.mozzarella.config.MozzarellaConfig.get().pollShowAuthor && !role.author().isEmpty();
    }

    // ==================== 分段着色（绑定投稿的名字与阵营标签） ====================

    /** 绑定投稿里各段之间的连接符：半角 {@code &}，用绑定分类色画。 */
    static final String JOINT_SEP = "&";

    /** 连接符的颜色（绑定分类色）：用户口径是"不着色或着绑定分类色"。详情页头部也用同一色。 */
    static final int JOINT_SEP_COLOR = 0xFF000000 | PollFaction.BOUND.color;

    /** 一段自己带颜色的文本。 */
    record ColoredPart(String text, int color) {
    }

    /**
     * 职业名的分段：绑定投稿按<b>各份自己的职业颜色</b>分段（"蘑菇大师" 一段、"牧羊人" 一段），
     * 普通投稿只有一段（沿用条目自己的颜色）。过暗的颜色照旧由 {@link #readable} 提亮。
     */
    static List<ColoredPart> nameParts(PollRole role, boolean brighten) {
        List<ColoredPart> parts = new ArrayList<>();
        if (role.isJoint()) {
            for (PollRole.Member member : role.members()) {
                parts.add(new ColoredPart(member.name(), nameColor(member.color(), brighten)));
            }
        }
        if (parts.isEmpty()) {
            parts.add(new ColoredPart(role.name(), nameColor(role.color(), brighten)));
        }
        return parts;
    }

    /**
     * 阵营标签的分段：绑定投稿按各份自己的阵营配色（"平民" 绿、"杀手方中立" 紫），
     * 普通投稿只有一段。
     */
    static List<ColoredPart> factionParts(PollRole role) {
        List<ColoredPart> parts = new ArrayList<>();
        if (role.isJoint()) {
            for (PollRole.Member member : role.members()) {
                String label = Component.translatable(member.faction().translationKey()).getString();
                if (parts.stream().noneMatch(part -> part.text().equals(label))) {
                    parts.add(new ColoredPart(label, member.faction().color));
                }
            }
        }
        if (parts.isEmpty()) {
            parts.add(new ColoredPart(Component.translatable(role.faction().translationKey()).getString(),
                    role.faction().color));
        }
        return parts;
    }

    private static int nameColor(int color, boolean brighten) {
        int readable = readable(color);
        return brighten ? lerpColor(readable, 0xFFFFFF, 0.35f) : readable;
    }

    /** 分段 + 连接符的总宽度。 */
    static int partsWidth(net.minecraft.client.gui.Font font, List<ColoredPart> parts, String sep) {
        int width = 0;
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                width += font.width(sep);
            }
            width += font.width(parts.get(i).text());
        }
        return width;
    }

    /** 逐段画，连接符另用一色（绑定投稿的名字与阵营标签共用）。返回画完后的右边界。 */
    static int drawParts(GuiGraphics g, net.minecraft.client.gui.Font font, List<ColoredPart> parts, int x, int y,
            String sep, int sepColor, boolean shadow) {
        int cursor = x;
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                g.drawString(font, sep, cursor, y, sepColor, shadow);
                cursor += font.width(sep);
            }
            ColoredPart part = parts.get(i);
            g.drawString(font, part.text(), cursor, y, part.color(), shadow);
            cursor += font.width(part.text());
        }
        return cursor;
    }

    /** 某个候选当前的票数（看不到票数时恒为 0）。结果面板也要用，故公开。 */
    public int votesOf(String key) {
        return tallies.getOrDefault(key, 0);
    }

    /** 本轮已确认投票的人数（看不到时服务端给的就是 0）。 */
    public int voterCount() {
        return voters;
    }

    /** 本人是不是投票管理员（管理员看得到每个选项的投票玩家）。 */
    public boolean isAdmin() {
        return admin;
    }

    private void clampScroll() {
        float max = Math.max(0, visible.size() * (CARD_H + CARD_GAP) - (listBottom() - listTop()));
        scroll = Math.max(0, Math.min(scroll, max));
    }

    // ==================== 交互 ====================

    /** 投 / 撤一票。详情页也会调它。已结束／已确认／管理员都不给改，并说明**具体原因**。 */
    public void toggle(PollRole role) {
        if (confirmed) {
            warn(Component.translatable("screen.mozzarella.poll.cannot.confirmed"));
            return;
        }
        if (ended) {
            warn(Component.translatable("screen.mozzarella.poll.cannot.ended"));
            return;
        }
        if (admin) {
            warn(Component.translatable("screen.mozzarella.poll.cannot.admin"));
            return;
        }
        if (picks.contains(role.key())) {
            picks.remove(role.key());
        } else if (picks.size() >= com.mozzarella.poll.RolePollManager.maxVotes()) {
            warn(Component.translatable("screen.mozzarella.poll.no_votes_left",
                    com.mozzarella.poll.RolePollManager.maxVotes()));
            return;
        } else {
            picks.add(role.key());
        }
        dirty = true;
        if (submitButton != null) {
            submitButton.setMessage(submitLabel());
        }
    }

    /** 底部提示行短暂显示这条原因（1.6 秒）。 */
    private void warn(Component text) {
        warnText = text;
        warnUntil = Util.getMillis() + 1600;
    }

    public boolean isPicked(PollRole role) {
        return picks.contains(role.key());
    }

    /** 点「提交投票」：先弹确认窗（确认后不可更改），确认才正式计票。 */
    private void requestSubmit() {
        if (!canEdit() || minecraft == null) {
            return;
        }
        minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(ok -> {
            minecraft.setScreen(this);
            if (ok) {
                submit(true);
            }
        }, Component.translatable("screen.mozzarella.poll.confirm.title"),
                Component.translatable("screen.mozzarella.poll.confirm.message"),
                Component.translatable("screen.mozzarella.poll.confirm.ok"),
                Component.translatable("gui.cancel")));
    }

    /**
     * 发包。
     *
     * @param confirm true = 正式计票（此后不能再改）；false = 只存草稿
     */
    private void submit(boolean confirm) {
        // 断线时界面也会被关掉，这时候发包会炸
        if (minecraft == null || minecraft.getConnection() == null) {
            return;
        }
        ClientPlayNetworking.send(new SubmitRolePollPayload(new ArrayList<>(picks), confirm));
        dirty = false;
        if (submitButton != null) {
            submitButton.setMessage(submitLabel());
        }
    }

    /** "详情"小按钮的矩形（x, y, w, h）——渲染和命中判定共用，免得两处算歪。 */
    private int[] detailPill(int cardLeft, int cardTop, int cardW) {
        int label = font.width(Component.translatable("screen.mozzarella.poll.detail"));
        int w = label + 10;
        return new int[]{cardLeft + cardW - 8 - w, cardTop + 24, w, 12};
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 0 || button == 1) && mouseY >= listTop() && mouseY < listBottom()) {
            int index = (int) ((mouseY - listTop() + scroll) / (CARD_H + CARD_GAP));
            int x = cardX();
            int w = cardWidth();
            if (index >= 0 && index < visible.size() && mouseX >= x && mouseX <= x + w) {
                PollRole role = visible.get(index);
                int cardTop = listTop() - (int) scroll + index * (CARD_H + CARD_GAP);
                int[] pill = detailPill(x, cardTop, w);
                boolean onPill = mouseX >= pill[0] && mouseX <= pill[0] + pill[2]
                        && mouseY >= pill[1] && mouseY <= pill[1] + pill[3];
                if (button == 1 || onPill) {
                    minecraft.setScreen(new RolePollDetailScreen(this, role));
                } else {
                    toggle(role);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (float) scrollY * (CARD_H + CARD_GAP);
        clampScroll();
        return true;
    }

    @Override
    public void onClose() {
        // 关窗只兜一手"存草稿"（confirm=false）：改过的票不丢，但仍然可改、也还没计票。
        // 正式计票必须走「提交投票」→ 确认窗，不能因为关窗就替玩家确认。
        if (dirty && canEdit()) {
            submit(false);
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ==================== 渲染 ====================

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, BG_TOP, BG_BOTTOM);
        // 顶部一层紫金光晕，纯装饰
        g.fillGradient(0, 0, width, 46, 0x40915BFF, 0x00000000);
    }

    /**
     * <b>{@code super.render} 必须放在最前面。</b>
     *
     * <p>1.20.5 起 {@code Screen#render} 第一句就是 {@code renderBackground}，所以
     * "自绘内容 → super.render" 的写法等于最后又把这层几乎不透明的底色盖回自绘内容上：
     * 带阴影的文字因为被 Font 抬了 0.03 的 z 侥幸留下来，所有 {@code fill}（卡片底、
     * 选中金光）和不带阴影的文字则被整片抹平。控件（标签、搜索框、按钮）都在 46~78 和
     * 底部 30px 那两条带里，和卡片列表不重叠，先画不影响观感。</p>
     */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderHeader(g);
        renderList(g, mouseX, mouseY);
        renderFooter(g);
    }

    private void renderHeader(GuiGraphics g) {
        int x = cardX();
        int w = cardWidth();

        // 标题：用流动渐变画，色相随时间走
        String title = Component.translatable("screen.mozzarella.poll.title").getString();
        float phase = (Util.getMillis() % 6000L) / 6000f;
        int from = hsvToRgb(phase, 0.45f, 1.0f);
        int to = hsvToRgb((phase + 0.25f) % 1f, 0.45f, 1.0f);
        drawGradientText(g, title, width / 2 - font.width(title) / 2, 16, from, to);

        String subtitle = showCounts
                ? Component.translatable("screen.mozzarella.poll.subtitle", PollBallot.count(), voters).getString()
                : Component.translatable("screen.mozzarella.poll.subtitle_hidden", PollBallot.count()).getString();
        g.drawString(font, subtitle, width / 2 - font.width(subtitle) / 2, 30, TEXT_DIM, false);

        // 右边：本人在这轮投票里的状态（管理员 / 已确认 / 已结束）
        String state = stateTag();
        if (!state.isEmpty()) {
            g.drawString(font, state, x + w - font.width(state), 30, GOLD, true);
        }

        // 剩余票数：一个候选点一个圆点（票数上限随候选数走，见 RolePollManager#maxVotes）
        int used = picks.size();
        int maxVotes = com.mozzarella.poll.RolePollManager.maxVotes();
        int pipX = x + w - 4;
        for (int i = maxVotes - 1; i >= 0; i--) {
            pipX -= 12;
            boolean filled = i < used;
            g.fill(pipX, 16, pipX + 8, 24, filled ? 0xFF000000 | GOLD : 0xFF33333F);
            if (!filled) {
                g.renderOutline(pipX, 16, 8, 8, 0xFF55556A);
            }
        }
        String votesLeft = Component.translatable("screen.mozzarella.poll.votes_left",
                maxVotes - used).getString();
        g.drawString(font, votesLeft, pipX - font.width(votesLeft) - 6, 16, TEXT_DIM, false);

        g.fill(x, 46, x + w, 47, 0x40FFFFFF);
    }

    /** 本人状态标签：管理员 > 已确认 > 已结束（都没命中就是空串）。 */
    private String stateTag() {
        String key = null;
        if (admin) {
            key = "screen.mozzarella.poll.tag.admin";
        } else if (confirmed) {
            key = "screen.mozzarella.poll.tag.confirmed";
        } else if (ended) {
            key = "screen.mozzarella.poll.tag.ended";
        }
        return key == null ? "" : Component.translatable(key).getString();
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        int top = listTop();
        int bottom = listBottom();
        int x = cardX();
        int w = cardWidth();

        g.enableScissor(x - 2, top, x + w + 2, bottom);
        int maxVotes = Math.max(1, tallies.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        for (int i = 0; i < visible.size(); i++) {
            int y = top - (int) scroll + i * (CARD_H + CARD_GAP);
            if (y + CARD_H < top || y > bottom) {
                continue;
            }
            boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY < y + CARD_H
                    && mouseY >= top && mouseY < bottom;
            renderCard(g, visible.get(i), x, y, w, hover, maxVotes, mouseX, mouseY);
        }
        g.disableScissor();

        if (visible.isEmpty()) {
            String empty = Component.translatable("screen.mozzarella.poll.no_match").getString();
            g.drawString(font, empty, width / 2 - font.width(empty) / 2, top + 20, TEXT_FAINT, false);
        }

        renderScrollbar(g, x + w + 4, top, bottom);
    }

    private void renderCard(GuiGraphics g, PollRole role, int x, int y, int w, boolean hover, int maxVotes,
            int mouseX, int mouseY) {
        boolean picked = picks.contains(role.key());
        int votes = votesOf(role.key());
        int tint = role.faction().color;

        g.fillGradient(x, y, x + w, y + CARD_H, PANEL_TOP, PANEL_BOTTOM);

        // 阵营色从左往右淡出：原版只有竖向渐变，横向自己用窄条拼
        int strips = 16;
        int stripW = Math.max(1, (w / 2) / strips);
        for (int s = 0; s < strips; s++) {
            int alpha = (int) (0x2A * (1f - s / (float) strips));
            g.fill(x + s * stripW, y, x + (s + 1) * stripW, y + CARD_H, (alpha << 24) | tint);
        }

        if (picked) {
            // 选中：整张卡罩一层金、加粗双层金边、左侧色条换成宽金条——要一眼能看出来
            float pulse = 0.55f + 0.45f * (float) Math.sin(Util.getMillis() / 380.0);
            g.fillGradient(x, y, x + w, y + CARD_H,
                    ((int) (0x50 * pulse) << 24) | GOLD, ((int) (0x1E * pulse) << 24) | GOLD);
            g.renderOutline(x, y, w, CARD_H, 0xFF000000 | GOLD);
            g.renderOutline(x + 1, y + 1, w - 2, CARD_H - 2, ((int) (0xB0 * pulse) << 24) | GOLD);
            g.fill(x, y, x + 5, y + CARD_H, 0xFF000000 | GOLD);
        } else {
            g.fill(x, y, x + 3, y + CARD_H, 0xFF000000 | tint);
            if (hover) {
                g.fill(x + 3, y, x + w, y + CARD_H, 0x1EFFFFFF);
                g.renderOutline(x, y, w, CARD_H, 0x70FFFFFF);
            }
        }

        int textX = x + 10;

        // 前三名奖牌（藏票数时也没有排名可言）
        int medal = showCounts ? topThree.indexOf(role.key()) : -1;
        if (medal >= 0 && votes > 0) {
            String tag = "#" + (medal + 1);
            g.drawString(font, tag, textX, y + 6, MEDALS[medal], true);
            textX += font.width(tag) + 5;
        }
        if (picked) {
            // 金底黑勾的选中徽章
            g.fill(textX, y + 4, textX + 13, y + 15, 0xFF000000 | GOLD);
            g.drawString(font, "✔", textX + 3, y + 6, 0x14141C, false);
            textX += 18;
        }

        // 职业名：绑定投稿按两份自己的职业颜色分段画（连接符用绑定分类色）；
        // 表里写了渐变的就画渐变；选中时整体提亮
        int nameColor = readable(role.color());
        if (picked) {
            nameColor = lerpColor(nameColor, 0xFFFFFF, 0.35f);
        }
        int nameLimit = Math.max(40, (x + w - (showCounts ? 84 : 40)) - textX);
        int nameEnd;
        List<ColoredPart> nameParts = nameParts(role, picked);
        if (nameParts.size() > 1 && partsWidth(font, nameParts, JOINT_SEP) <= nameLimit) {
            nameEnd = drawParts(g, font, nameParts, textX, y + 6, JOINT_SEP, JOINT_SEP_COLOR, true);
        } else {
            String name = trim(role.name(), nameLimit);
            if (role.hasGradient()) {
                int second = readable(role.color2());
                drawGradientText(g, name, textX, y + 6, nameColor,
                        picked ? lerpColor(second, 0xFFFFFF, 0.35f) : second);
            } else {
                g.drawString(font, name, textX, y + 6, nameColor, true);
            }
            nameEnd = textX + font.width(name);
        }

        // 阵营小标签：绑定投稿列出各份自己的阵营（"平民&杀手方中立"，各用自己阵营色），放不下就不画
        List<ColoredPart> factionParts = factionParts(role);
        int factionW = partsWidth(font, factionParts, JOINT_SEP);
        if (nameEnd + 8 + factionW < x + w - (showCounts ? 84 : 40)) {
            drawParts(g, font, factionParts, nameEnd + 8, y + 6, JOINT_SEP, JOINT_SEP_COLOR, false);
        }

        // "详情"小按钮
        int[] pill = detailPill(x, y, w);
        boolean onPill = mouseX >= pill[0] && mouseX <= pill[0] + pill[2]
                && mouseY >= pill[1] && mouseY <= pill[1] + pill[3];
        g.fill(pill[0], pill[1], pill[0] + pill[2], pill[1] + pill[3], onPill ? 0xC0463A6A : 0x80282838);
        g.renderOutline(pill[0], pill[1], pill[2], pill[3], onPill ? 0xFFB79BFF : 0xFF4A4A5E);
        g.drawString(font, Component.translatable("screen.mozzarella.poll.detail"),
                pill[0] + 5, pill[1] + 2, onPill ? 0xFFFFFF : 0xB0A8C8, false);

        // 第二行：应援语 + 制作人，右边给"详情"按钮让位（职业目标改到详情页里看）
        // 绑定投稿把每一份的应援语都放出来（cheerAll 用" / "连起来），只显示第一份等于白写
        String author = showAuthor(role) ? "@" + role.author() : "";
        int authorW = author.isEmpty() ? 0 : Math.min(96, font.width(author));
        int line2Right = pill[0] - 8;
        String cheer = trim(role.cheerAll(), Math.max(40, line2Right - authorW - 8 - (x + 10)));
        g.drawString(font, cheer, x + 10, y + 22, picked ? TEXT_MAIN : TEXT_DIM, false);
        if (!author.isEmpty()) {
            g.drawString(font, trim(author, 96), line2Right - authorW, y + 22, TEXT_FAINT, false);
        }

        // 票数 + 票数条（普通玩家看不到，位置也就空出来给别的用）
        if (showCounts) {
            String count = String.valueOf(votes);
            int countColor = votes > 0 ? GOLD : 0xFF55556A;
            g.drawString(font, count, x + w - 10 - font.width(count), y + 5, countColor, true);
            String unit = Component.translatable("screen.mozzarella.poll.unit").getString();
            g.drawString(font, unit, x + w - 12 - font.width(count) - font.width(unit), y + 5,
                    TEXT_FAINT, false);

            int barW = 46;
            int barX = x + w - 10 - barW;
            g.fill(barX, y + 17, barX + barW, y + 20, 0xFF23232E);
            if (votes > 0) {
                int filled = Math.max(2, (int) (barW * (votes / (float) maxVotes)));
                g.fillGradient(barX, y + 17, barX + filled, y + 20, 0xFF000000 | tint, 0xFF000000 | GOLD);
            }
        }
    }

    private void renderScrollbar(GuiGraphics g, int x, int top, int bottom) {
        int total = visible.size() * (CARD_H + CARD_GAP);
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

    private void renderFooter(GuiGraphics g) {
        int x = cardX();
        int w = cardWidth();
        g.fill(x, listBottom() + 4, x + w, listBottom() + 5, 0x30FFFFFF);

        // 红字警告会顶掉常规提示，两者共用这一行，不去挤按钮。
        // 第 18 项：警告内容要说清**为什么**不能选（已确认 / 已结束 / 是管理员 / 票投满了），
        // 不再一律写成"已投 X 票，需减少"。
        boolean warning = Util.getMillis() < warnUntil && warnText != null;
        String line = warning
                ? warnText.getString()
                : Component.translatable("screen.mozzarella.poll.hint").getString();
        g.drawString(font, line, width / 2 - font.width(line) / 2, height - 44,
                warning ? 0xFF6B6B : TEXT_FAINT, warning);
    }

    // ==================== 绘制小工具 ====================

    /** 逐字插值的渐变文字。字数不多，性能无所谓，观感提升明显。 */
    private void drawGradientText(GuiGraphics g, String text, int x, int y, int from, int to) {
        int total = Math.max(1, text.length() - 1);
        int cursor = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            g.drawString(font, ch, cursor, y, lerpColor(from, to, i / (float) total), true);
            cursor += font.width(ch);
        }
    }

    private String trim(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(4, maxWidth - font.width("…"))) + "…";
    }

    static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int gg = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return (r << 16) | (gg << 8) | bl;
    }

    /**
     * 把过暗的投稿色提亮到能看清。
     *
     * <p>文档里有好几个 {@code #000000} / {@code 070707} 的职业（隐匿、食指、雾影），
     * 原样画在深色卡片上等于没画。</p>
     */
    static int readable(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        float lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
        if (lum >= 0.35f) {
            return color;
        }
        float k = (0.35f - lum) * 1.6f;
        return lerpColor(color, 0xFFFFFF, Math.min(0.75f, k));
    }

    /** 自己算 HSV→RGB，不碰 java.awt（AWT 在部分平台会拖起一整套图形栈）。 */
    private static int hsvToRgb(float h, float s, float v) {
        int sector = (int) (h * 6) % 6;
        float f = h * 6 - (int) (h * 6);
        int p = (int) (v * (1 - s) * 255);
        int q = (int) (v * (1 - f * s) * 255);
        int t = (int) (v * (1 - (1 - f) * s) * 255);
        int val = (int) (v * 255);
        return switch (sector) {
            case 0 -> (val << 16) | (t << 8) | p;
            case 1 -> (q << 16) | (val << 8) | p;
            case 2 -> (p << 16) | (val << 8) | t;
            case 3 -> (p << 16) | (q << 8) | val;
            case 4 -> (t << 16) | (p << 8) | val;
            default -> (val << 16) | (p << 8) | q;
        };
    }

    // ==================== 阵营筛选按钮 ====================

    private class TabButton extends Button {

        private final PollFaction target;
        private final int accent;

        TabButton(int x, int y, int w, int h, Component label, int accent, PollFaction target) {
            super(x, y, w, h, label, b -> {
            }, DEFAULT_NARRATION);
            this.target = target;
            this.accent = accent;
        }

        @Override
        public void onPress() {
            filter = target;
            scroll = 0;
            rebuildVisible();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean active = filter == target;
            int bg = active ? (0x60000000 | accent) : (isHovered() ? 0x50202030 : 0x40141420);
            g.fill(getX(), getY(), getX() + width, getY() + height, bg);
            g.renderOutline(getX(), getY(), width, height,
                    active ? (0xFF000000 | accent) : 0xFF3A3A48);
            g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 5,
                    active ? 0xFFFFFF : accent);
        }
    }
}
