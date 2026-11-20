package com.mozzarella.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.ConfigCompact.annotation.ConfigSync;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Mozzarella 职业配置界面（自绘版，1.12.2.2）。
 *
 * <p><b>只换皮、不动数据层</b>：字段仍是 {@link MozzarellaConfig} 上的扁平字段（{@code @ConfigSync}
 * 反射同步 / 上传链路 / ${token} 介绍校验全靠扁平字段），本界面只负责用反射读注解渲染 +
 * 写回内存实例；保存走既有链路（{@code HANDLER.save()} → 触发已注册的 save 监听器 → 上传服务器广播）。</p>
 *
 * <p>结构：顶部搜索框 + 保存/恢复默认；第二行 7 个阵营大类 tab；列表区每个职业一个可折叠组；
 * 每行控件右对齐 + 行尾「↺」单项重置；开关红/绿着色；色块带当前颜色预览；右侧滚动拉条；
 * 搜索时跨分类平铺匹配字段。调色子界面用自绘滑块，拖动即实时更新预览。</p>
 */
public final class MozzarellaConfigScreen {

    private MozzarellaConfigScreen() {
    }

    public static Screen create(@Nullable Screen parent) {
        return new ConfigScreen(parent);
    }

    // ==================== 阵营大类 ====================

    private enum Group {
        CIVILIAN("config.mozzarella.group.civilian"),
        VIGILANTE("config.mozzarella.group.vigilante"),
        KILLER("config.mozzarella.group.killer"),
        KILLER_NEUTRAL("config.mozzarella.group.killer_neutral"),
        INDEPENDENT_NEUTRAL("config.mozzarella.group.independent_neutral"),
        MODIFIER("config.mozzarella.group.modifier"),
        OTHER("config.mozzarella.group.other");

        final String nameKey;

        Group(String nameKey) {
            this.nameKey = nameKey;
        }

        Component display() {
            return Component.translatable(nameKey);
        }
    }

    /** 现有 @ConfigEntry.Category → 新 7 大类。Bug 187：亡命凑so 独立类目归杀手大类。 */
    private static final Map<String, Group> CATEGORY_GROUP = new HashMap<>();

    static {
        for (String c : new String[] { "fanny", "saeki_miria", "scene", "natsume", "tono_hanna",
                "houshou_margo", "nikaido_hiro", "hikami_meruru", "sakuraba_ema", "tachibana_sherii" }) {
            CATEGORY_GROUP.put(c, Group.CIVILIAN);
        }
        for (String c : new String[] { "soyokokoda", "sansi" }) {
            CATEGORY_GROUP.put(c, Group.VIGILANTE);
        }
        for (String c : new String[] { "rien", "pig_bo", "haiqing", "koishi", "judas", "faker", "bad_soyokokoda",
                "cluster" }) {
            CATEGORY_GROUP.put(c, Group.KILLER);
        }
        for (String c : new String[] { "meituan",
                "loose_soyokokoda" }) { // Bug 191：亡命凑so 配置移到独立中立分页
            CATEGORY_GROUP.put(c, Group.INDEPENDENT_NEUTRAL);
        }
        // 第 192 项（用户 10/1）：绝境信徒是**修饰符**，之前漏登记 → 在界面上被归到"其它"。
        CATEGORY_GROUP.put("worm", Group.MODIFIER);
        CATEGORY_GROUP.put("desperate_faith", Group.MODIFIER);
        CATEGORY_GROUP.put("train_wine", Group.MODIFIER); // 列车的酒（2.1.0-beta.7）
        // 第 216 项（用户 10/1）：富士犯也是漏登记 → 同样落到"其它"；它是独立中立，放到该分页。
        CATEGORY_GROUP.put("oil_can_apples", Group.INDEPENDENT_NEUTRAL);
        CATEGORY_GROUP.put("elevator", Group.OTHER); // Bug 修复 165：电梯冷却配置
        CATEGORY_GROUP.put("vote", Group.OTHER);
    }

    // ==================== 字段元数据（反射一次，缓存） ====================

    private static final class FieldInfo {
        final Field field;
        final String name;
        final String category;
        final Group group;
        final boolean sync;
        final boolean slider;
        final boolean color;
        final boolean bool;
        final boolean floating;
        final int min;
        final int max;
        /** 本行是否被用户改动过（改动过 → 重置按钮可用；按下重置后清回 false）。 */
        boolean touched;
        /** 本行当前的"↺"按钮（每次重建刷新；行不在视野内时为 null）。 */
        Button resetButton;

        /** 不重建整表、只即时刷新本行重置按钮的可用态（滑条/数值框等不触发 rebuildList 的控件用）。 */
        void refreshReset() {
            if (resetButton == null) {
                return;
            }
            resetButton.active = touched || !java.util.Objects.equals(value(), defaultValue());
        }

        FieldInfo(Field field, String category, Group group) {
            this.field = field;
            this.name = field.getName();
            this.category = category;
            this.group = group;
            this.sync = field.isAnnotationPresent(ConfigSync.class);
            Class<?> t = field.getType();
            this.bool = t == boolean.class;
            this.floating = t == double.class || t == float.class;
            this.color = field.isAnnotationPresent(ConfigEntry.ColorPicker.class);
            ConfigEntry.BoundedDiscrete bounds = field.getAnnotation(ConfigEntry.BoundedDiscrete.class);
            // 1.13.2.3：可调跨度 > 100 的项改用<b>整数输入框</b>——范围一大（0~600、0~2000 之类），
            // 滑块的步长细到要拖上千格才能落到目标值，实际根本调不准。跨度 ≤ 100 的仍用滑块
            //（几十格内拖动更快），布尔/浮点/颜色本就走各自控件。
            this.slider = !bool && !floating && !color && bounds != null
                    && (bounds.max() - bounds.min()) <= 100;
            this.min = bounds != null ? (int) bounds.min() : 0;
            this.max = bounds != null ? (int) bounds.max() : 0;
        }

        String displayName() {
            return lang("text.autoconfig.mozzarella.option." + name);
        }

        @Nullable
        String tooltip() {
            String key = "text.autoconfig.mozzarella.option." + name + ".@Tooltip";
            return Language.getInstance().has(key) ? lang(key) : null;
        }

        String categoryDisplay() {
            return lang("text.autoconfig.mozzarella.category." + category);
        }

        Object value() {
            // Bug 修复 156：界面编辑先落草稿，保存时才提交——这里优先显示草稿值。
            if (DRAFT.containsKey(this)) {
                return DRAFT.get(this);
            }
            try {
                field.setAccessible(true);
                return field.get(MozzarellaConfig.get());
            } catch (Exception e) {
                return null;
            }
        }

        void setValue(Object v) {
            // Bug 修复 156：不再即时写本地实例（本地"保存后命令一同更新"）——只记草稿。
            DRAFT.put(this, v);
            // 1.12.2.25：任何用户改动都视为"触碰过"，重置按钮即时可用（即使又改回默认值）。
            touched = true;
        }

        /** 保存时把草稿真正写进本地实例（Bug 修复 156）。 */
        void commitLive(Object v) {
            try {
                field.setAccessible(true);
                field.set(MozzarellaConfig.get(), v);
            } catch (Exception e) {
                com.mozzarella.MozzarellaMod.LOGGER.error("Config set failed: {}", name, e);
            }
        }

        /** 字段的默认值（读全新默认实例，AutoConfig 默认 = 字段初始化值）。 */
        Object defaultValue() {
            try {
                field.setAccessible(true);
                return field.get(DEFAULTS);
            } catch (Exception e) {
                return null;
            }
        }
    }

    /** 全新默认实例（只读，作为单项重置的默认值来源）。 */
    private static final MozzarellaConfig DEFAULTS = new MozzarellaConfig();

    private static final List<FieldInfo> FIELDS = new ArrayList<>();

    /**
     * Bug 修复 156：界面编辑<b>草稿</b>。改动只落这里，本地实例在点「保存」时随上传命令
     * 一并提交（不再"改了立刻在本地生效"）；关闭不保存则丢弃。每次打开界面先清空。
     */
    private static final Map<FieldInfo, Object> DRAFT = new HashMap<>();

    static {
        for (Field field : MozzarellaConfig.class.getDeclaredFields()) {
            ConfigEntry.Category category = field.getAnnotation(ConfigEntry.Category.class);
            if (category == null) {
                continue;
            }
            Group group = CATEGORY_GROUP.getOrDefault(category.value(), Group.OTHER);
            FIELDS.add(new FieldInfo(field, category.value(), group));
        }
        FIELDS.sort(Comparator.comparing(f -> f.name));
    }

    private static String lang(String key) {
        return Language.getInstance().getOrDefault(key);
    }

    // ==================== 主界面 ====================

    private static final int TOP_BAR = 64;
    private static final int ROW_H = 22;
    private static final int LABEL_X = 14;
    /** 行尾「↺」重置按钮的宽度。 */
    private static final int RESET_W = 22;

    private static final class ConfigScreen extends Screen {

        private final Screen parent;
        private Group selectedGroup = Group.CIVILIAN;
        private String query = "";
        private final Set<String> expanded = new HashSet<>();
        private int scroll;
        private boolean dirty;
        private boolean closing;

        private final List<GuiEventListener> rowWidgets = new ArrayList<>();
        private final List<Button> tabButtons = new ArrayList<>();
        /** 颜色预览方块（自绘，非控件），rebuild 时清空。 */
        private final List<ColorPreview> colorPreviews = new ArrayList<>();
        /**
         * 数值输入框（第 87 项）：输入过程中<b>不</b>校正，等"输入结束"再夹回范围。
         *
         * <p>旧实现每敲一个键就把值夹进 [min,max]：想输 200（范围 25~300）时，敲下 "2" 就被夹成 25，
         * 于是永远输不进 200，只能复制粘贴。现在只在 Enter / 失焦 / 切页 / 关闭界面时校正，
         * 所以"2"→"20"→"200" 能正常敲完。</p>
         */
        private final List<NumericBox> numericBoxes = new ArrayList<>();
        private EditBox searchBox;
        private Button saveButton;
        private Button resetButton;

        private record ColorPreview(FieldInfo f, int x, int y, int w, int h) {
        }

        /** 一个数值输入框与它对应的字段。 */
        private record NumericBox(EditBox box, FieldInfo f) {
        }

        ConfigScreen(@Nullable Screen parent) {
            super(Component.translatable("text.autoconfig.mozzarella.title"));
            this.parent = parent;
            DRAFT.clear(); // Bug 修复 156：每次打开界面重新从本地实例取基准
            for (FieldInfo f : FIELDS) {
                f.touched = false; // 1.12.2.25：打开即视为未触碰（重置按钮默认禁用）
            }
        }

        // ---------------- 行模型 ----------------

        private List<Object> computeRows() {
            List<Object> rows = new ArrayList<>();
            String q = query.trim().toLowerCase(Locale.ROOT);
            if (!q.isEmpty()) {
                for (FieldInfo f : FIELDS) {
                    if (matches(f, q)) {
                        rows.add(f);
                    }
                }
                return rows;
            }
            // 按分类显式分组：字段按名排序会把 scene 的 rcCar*/scene* 劈成两段（中间隔着 saekiMiria*），
            // 依赖"字段连续"会导致同一职业出现两个组头（"2 个稀音"）。TreeMap 保证分类按名有序。
            Map<String, List<FieldInfo>> byCat = new java.util.TreeMap<>();
            for (FieldInfo f : FIELDS) {
                if (f.group != selectedGroup) {
                    continue;
                }
                byCat.computeIfAbsent(f.category, k -> new ArrayList<>()).add(f);
            }
            for (Map.Entry<String, List<FieldInfo>> e : byCat.entrySet()) {
                rows.add(e.getKey()); // 组头（String = category 名）
                if (expanded.contains(e.getKey())) {
                    rows.addAll(e.getValue());
                }
            }
            return rows;
        }

        private static boolean matches(FieldInfo f, String q) {
            return f.name.toLowerCase(Locale.ROOT).contains(q)
                    || f.displayName().toLowerCase(Locale.ROOT).contains(q)
                    || f.categoryDisplay().toLowerCase(Locale.ROOT).contains(q)
                    || lang(f.group.nameKey).toLowerCase(Locale.ROOT).contains(q);
        }

        private int visibleRows() {
            return Math.max(1, (height - TOP_BAR - 24) / ROW_H);
        }

        private int maxScroll() {
            return Math.max(0, computeRows().size() - visibleRows());
        }

        /** 控件右边界（留出行尾重置按钮）。 */
        private int controlRight() {
            return width - RESET_W - 12;
        }

        private void rebuildList() {
            normalizeNumericBoxes(); // 第 87 项：重建之前先把没输完的数值夹回范围
            for (GuiEventListener w : rowWidgets) {
                removeWidget(w);
            }
            rowWidgets.clear();
            colorPreviews.clear();
            numericBoxes.clear();
            List<Object> rows = computeRows();
            scroll = Math.min(scroll, maxScroll());
            int first = scroll;
            int last = Math.min(rows.size(), scroll + visibleRows());
            for (int i = first; i < last; i++) {
                int y = TOP_BAR + (i - scroll) * ROW_H;
                Object row = rows.get(i);
                if (row instanceof String category) {
                    boolean open = expanded.contains(category);
                    Button header = new HeaderButton(LABEL_X - 6, y, width - LABEL_X * 2 + 12, ROW_H - 2,
                            category, open, () -> {
                                if (open) {
                                    expanded.remove(category);
                                } else {
                                    expanded.add(category);
                                }
                                rebuildList();
                            });
                    rowWidgets.add(addRenderableWidget(header));
                } else if (row instanceof FieldInfo f) {
                    // 第 127 项：不在当前判定等级里的配置项一律禁用（改不了）
                    int before = rowWidgets.size();
                    addFieldRow(f, y);
                    if (gatedOff(f)) {
                        for (int k = before; k < rowWidgets.size(); k++) {
                            // rowWidgets 存的是 GuiEventListener，能用 active 的是 AbstractWidget
                            if (rowWidgets.get(k)
                                    instanceof net.minecraft.client.gui.components.AbstractWidget w) {
                                w.active = false;
                            }
                        }
                    }
                }
            }
        }

        private static String categoryDisplay(String category) {
            return lang("text.autoconfig.mozzarella.category." + category);
        }

        /**
         * 第 127 项：既视感的三个"判定等级"各自只有一部分配置项有意义，其余的在界面里禁用。
         *
         * <p>键 = 字段名，值 = 需要哪个等级（0 宽容 / 1 标准 / 2 严苛）；
         * 只有"通用"项（蓄力、半径、人数门槛、窗口、彩蛋概率……）不在表里，永远可改。</p>
         */
        private static final Map<String, Integer> MODE_GATED = Map.ofEntries(
                Map.entry("hiroDejaVuCooldownSeconds", 0),
                Map.entry("hiroDejaVuShowCooldown", 0),
                Map.entry("hiroDejaVuCrowdRadiusBlocks", 1),
                Map.entry("hiroDejaVuResetCount", 1),
                Map.entry("hiroDejaVuResetSeconds", 1),
                Map.entry("hiroDejaVuCrowdRequireSight", 1));

        /** 这一行是不是"当前等级用不上"——用不上就禁用。 */
        private static boolean gatedOff(FieldInfo f) {
            Integer need = MODE_GATED.get(f.name);
            return need != null && need != MozzarellaConfig.get().hiroDejaVuMode;
        }

        private void addFieldRow(FieldInfo f, int y) {
            int right = controlRight();
            // —— 每行都有的单项重置按钮（恢复字段默认值）——
            // 1.12.2.25（调整二）：被改动过（touched）或当前值≠默认值时可用；
            // 按下重置后 touched 清回、值回默认 → 本行即时禁用。
            boolean atDefault = java.util.Objects.equals(f.value(), f.defaultValue());
            Button reset = Button.builder(Component.literal("↺"), b -> {
                        f.setValue(f.defaultValue());
                        f.touched = false;
                        dirty = true;
                        // 第 96 项：**先落新值、再把输入框文本对齐过去**（顺序不能反：
                        // 对齐用的是 f.value()，反了就是把旧值又写回框里）。
                        discardNumericEdits();
                        rebuildList();
                    })
                    .bounds(width - RESET_W - 6, y, RESET_W, ROW_H - 2)
                    .build();
            reset.active = f.touched || !atDefault;
            f.resetButton = reset;
            rowWidgets.add(addRenderableWidget(reset));

            if (f.bool) {
                Button toggle = new ToggleButton(right - 56, y, 56, ROW_H - 2, f, () -> {
                    f.setValue(!(Boolean) f.value());
                    dirty = true;
                    rebuildList();
                });
                rowWidgets.add(addRenderableWidget(toggle));
            } else if (f.color) {
                int btnW = 80;
                Button colorBtn = Button.builder(Component.translatable("config.mozzarella.color_click"),
                        b -> openColorPicker(f))
                        .bounds(right - btnW, y, btnW, ROW_H - 2)
                        .build();
                rowWidgets.add(addRenderableWidget(colorBtn));
                // 预览方块与点击按钮相互独立：方块在按钮左侧（自绘，实时显示当前颜色）
                colorPreviews.add(new ColorPreview(f, right - btnW - 30, y, 24, ROW_H - 2));
            } else if (f.slider) {
                AbstractSliderButton slider = new ConfigSlider(right - 150, y, 150, ROW_H - 2, f);
                rowWidgets.add(addRenderableWidget(slider));
            } else {
                EditBox box = new EditBox(font, right - 80, y, 80, ROW_H - 2, Component.empty());
                box.setFilter(s -> s.matches("-?[0-9]*\\.?[0-9]*"));
                box.setResponder(null);
                box.setValue(String.valueOf(f.value()));
                box.setResponder(s -> {
                    // 第 87 项：输入过程中**只接受范围内的值**，超范围/没输完一律先不管，
                    // 更不改写输入框里的文本（一改写就没法继续往后敲了）。校正放到
                    // normalizeNumericBoxes()（Enter / 失焦 / 切页 / 关界面）。
                    if (s.isEmpty() || s.equals("-") || s.equals(".") || s.equals("-.")) {
                        return;
                    }
                    if (f.floating) {
                        try {
                            double v = Double.parseDouble(s);
                            if (f.max > f.min && (v < f.min || v > f.max)) {
                                return; // 还没输完 or 超范围：等输入结束再夹
                            }
                            if (!Double.valueOf(v).equals(((Number) f.value()).doubleValue())) {
                                f.setValue(v);
                                dirty = true;
                                f.refreshReset();
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    } else {
                        try {
                            int v = Integer.parseInt(s);
                            if (f.max > f.min && (v < f.min || v > f.max)) {
                                return;
                            }
                            if (!Integer.valueOf(v).equals(f.value())) {
                                f.setValue(v);
                                dirty = true;
                                f.refreshReset();
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                });
                numericBoxes.add(new NumericBox(box, f));
                rowWidgets.add(addRenderableWidget(box));
            }
        }

        /**
         * 第 96 项：把数值输入框的文本对齐到<b>字段当前值</b>，让随后的
         * {@link #normalizeNumericBoxes()} 成为空操作。
         *
         * <p>要解决的问题：{@code rebuildList()} 一开头就会归一化数值框，而它会拿框里的文本
         * 反过来写字段——"按下 ↺ 把值改回默认 → 重建 → 归一化又把旧文本写回去"，
         * 表现出来就是<b>点重置没反应</b>。</p>
         *
         * <p><b>调用时机必须在"改完字段值之后"</b>：本方法读的是 {@code f.value()}，
         * 先调用就等于把旧值对齐进框里，重置照样被覆盖（alpha.27 就是这么写错的）。</p>
         */
        private void discardNumericEdits() {
            for (NumericBox nb : numericBoxes) {
                nb.box().setValue(String.valueOf(nb.f().value()));
            }
        }

        /**
         * 第 87 项：把每个数值输入框里"还没校正"的文本夹回 [min,max] 并写回。
         *
         * <p>在 Enter、鼠标点击别处、切页/重建列表、保存与关闭界面时调用；
         * 空文本或解析失败就还原成字段当前值（等于放弃这次输入）。</p>
         */
        private void normalizeNumericBoxes() {
            for (NumericBox nb : numericBoxes) {
                EditBox box = nb.box();
                FieldInfo f = nb.f();
                String s = box.getValue();
                if (f.floating) {
                    double v;
                    try {
                        v = Double.parseDouble(s);
                    } catch (NumberFormatException e) {
                        box.setValue(String.valueOf(f.value()));
                        continue;
                    }
                    if (f.max > f.min) {
                        v = Math.max(f.min, Math.min(f.max, v));
                    }
                    box.setValue(String.valueOf(v));
                    if (!Double.valueOf(v).equals(((Number) f.value()).doubleValue())) {
                        f.setValue(v);
                        dirty = true;
                        f.refreshReset();
                    }
                } else {
                    int v;
                    try {
                        v = Integer.parseInt(s);
                    } catch (NumberFormatException e) {
                        box.setValue(String.valueOf(f.value()));
                        continue;
                    }
                    if (f.max > f.min) {
                        v = Math.max(f.min, Math.min(f.max, v));
                    }
                    box.setValue(String.valueOf(v));
                    if (!Integer.valueOf(v).equals(f.value())) {
                        f.setValue(v);
                        dirty = true;
                        f.refreshReset();
                    }
                }
            }
        }

        /** 第 87 项：Enter = 结束输入（立即校正当前框）。 */
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode == 257 || keyCode == 335) { // GLFW_KEY_ENTER / KEY_KP_ENTER
                normalizeNumericBoxes();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        private void openColorPicker(FieldInfo f) {            int current = (Integer) f.value() & 0xFFFFFF;
            Minecraft.getInstance().setScreen(new ColorPickerScreen(this, f, current, color -> {
                f.setValue(color);
                dirty = true;
                f.refreshReset();
            }));
        }

        // ---------------- 界面骨架 ----------------

        @Override
        protected void init() {
            super.init();
            tabButtons.clear();
            int x = 8;
            int tw = Math.min(96, (width - 16) / Group.values().length - 4);
            for (Group g : Group.values()) {
                TabButton tab = new TabButton(x, 32, tw, 20, g);
                x += tw + 4;
                addRenderableWidget(tab);
                tabButtons.add(tab);
            }

            searchBox = new EditBox(font, 8, 8, Math.max(120, width - 300), 18,
                    Component.translatable("config.mozzarella.search_hint"));
            searchBox.setHint(Component.translatable("config.mozzarella.search_hint"));
            searchBox.setResponder(s -> {
                if (!s.equals(query)) {
                    query = s;
                    scroll = 0;
                    rebuildList();
                }
            });
            addRenderableWidget(searchBox);

            saveButton = Button.builder(Component.translatable("config.mozzarella.save"),
                    b -> saveAndClose())
                    .bounds(width - 168, 6, 78, 20)
                    .build();
            resetButton = Button.builder(Component.translatable("config.mozzarella.reset"),
                    b -> confirmReset())
                    .bounds(width - 84, 6, 76, 20)
                    .build();
            addRenderableWidget(saveButton);
            addRenderableWidget(resetButton);
            rebuildList();
        }

        private void saveAndClose() {
            normalizeNumericBoxes(); // 第 87 项：保存前收尾校正，别把没输完的值漏过去
            // Bug 修复 156：把草稿写进本地实例，再走既有保存链路（save 监听 → 上传服务器广播）
            for (Map.Entry<FieldInfo, Object> e : DRAFT.entrySet()) {
                e.getKey().commitLive(e.getValue());
            }
            DRAFT.clear();
            MozzarellaConfig.HANDLER.save();
            dirty = false;
            closing = true;
            onClose();
        }

        /** 放弃全部未保存的草稿（Bug 修复 156：本地实例从未被改动，无需回滚）。 */
        private void discardDraft() {
            DRAFT.clear();
        }

        private void confirmReset() {
            Minecraft.getInstance().setScreen(new ConfirmScreen(ok -> {
                if (ok) {
                    // Bug 修复 156：恢复默认同样先落草稿，保存时才生效
                    DRAFT.clear();
                    for (FieldInfo f : FIELDS) {
                        f.setValue(f.defaultValue());
                    }
                    // 第 96 项：落完全部默认值之后再对齐输入框文本（顺序见 addFieldRow 里的 ↺）。
                    discardNumericEdits();
                    dirty = true;
                    scroll = 0;
                    rebuildList();
                    Minecraft.getInstance().setScreen(this);
                } else {
                    Minecraft.getInstance().setScreen(this);
                }
            },
                    Component.translatable("config.mozzarella.confirm_reset_title"),
                    Component.translatable("config.mozzarella.confirm_reset_message"),
                    Component.translatable("config.mozzarella.confirm_reset_yes"),
                    Component.translatable("config.mozzarella.confirm_reset_no")));
        }

        @Override
        public void onClose() {
            normalizeNumericBoxes(); // 第 87 项：关界面前收尾校正
            if (dirty && !closing) {
                closing = true;
                Minecraft.getInstance().setScreen(new ConfirmScreen(ok -> {
                    if (ok) {
                        // Bug 修复 156：确认保存 → 提交草稿 + 既有保存/上传链路
                        for (Map.Entry<FieldInfo, Object> e : DRAFT.entrySet()) {
                            e.getKey().commitLive(e.getValue());
                        }
                        DRAFT.clear();
                        MozzarellaConfig.HANDLER.save();
                    } else {
                        discardDraft(); // 放弃：本地实例本就没动过
                    }
                    closing = false;
                    Minecraft.getInstance().setScreen(parent);
                },
                        Component.translatable("config.mozzarella.confirm_save_title"),
                        Component.translatable("config.mozzarella.confirm_save_message"),
                        Component.translatable("config.mozzarella.confirm_save_yes"),
                        Component.translatable("config.mozzarella.confirm_save_no")));
                return;
            }
            discardDraft();
            closing = false;
            Minecraft.getInstance().setScreen(parent);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (mouseY > TOP_BAR) {
                int delta = scrollY > 0 ? -1 : 1;
                int next = Math.max(0, Math.min(maxScroll(), scroll + delta));
                if (next != scroll) {
                    scroll = next;
                    rebuildList();
                }
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        /** 点击滚动拉条 → 跳转。 */
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            // 第 87 项：点别处 = 结束输入，先把没输完的数值夹回范围（点在输入框上时不受影响：
            // 那条路径会重新聚焦 Input，值已经校正过一遍而已）
            normalizeNumericBoxes();
            int max = maxScroll();
            int trackTop = TOP_BAR;
            int trackBottom = height - 22;
            if (max > 0 && mouseX >= width - 12 && mouseX <= width - 4
                    && mouseY > trackTop && mouseY < trackBottom) {
                int trackH = trackBottom - trackTop;
                int thumbH = thumbHeight(trackH);
                int usable = trackH - thumbH;
                int next = (int) ((mouseY - trackTop - thumbH / 2.0) / usable * max);
                scroll = Mth.clamp(next, 0, max);
                rebuildList();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        private int thumbHeight(int trackH) {
            int total = computeRows().size();
            if (total <= 0) {
                return trackH;
            }
            return Math.max(18, trackH * visibleRows() / total);
        }

        // ---------------- 渲染 ----------------

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderBackground(g, mouseX, mouseY, delta);
            // 顶栏标题已移除（与搜索框重叠，见 init 里 searchBox 占位）
            g.fill(4, TOP_BAR - 4, width - 4, height - 4, 0x66101010);
            g.enableScissor(4, TOP_BAR - 4, width - 4, height - 4);

            List<Object> rows = computeRows();
            boolean searching = !query.trim().isEmpty();
            int first = scroll;
            int last = Math.min(rows.size(), scroll + visibleRows());
            int labelMaxX = controlRight() - 8;
            // 颜色预览方块（在 scissor 内，随滚动裁切）
            for (ColorPreview p : colorPreviews) {
                int color = (Integer) p.f().value() & 0xFFFFFF;
                g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), 0xFF000000);
                g.fill(p.x() + 1, p.y() + 1, p.x() + p.w() - 1, p.y() + p.h() - 1, 0xFF000000 | color);
            }
            for (int i = first; i < last; i++) {
                int y = TOP_BAR + (i - scroll) * ROW_H;
                Object row = rows.get(i);
                if (row instanceof String category) {
                    g.fill(LABEL_X - 8, y, width - LABEL_X + 8, y + ROW_H - 2, 0x55202020);
                } else if (row instanceof FieldInfo f) {
                    String prefix = searching ? f.categoryDisplay() + " > " : "";
                    String text = font.plainSubstrByWidth(prefix + f.displayName(), labelMaxX - LABEL_X);
                    g.drawString(font, text, LABEL_X, y + 6, 0xFFFFFF);
                    if (!f.sync) {
                        g.drawString(font, Component.translatable("config.mozzarella.local_only")
                                        .withStyle(ChatFormatting.GRAY),
                                width - 176, y + 6, 0x888888);
                    }
                    if (mouseY > y && mouseY < y + ROW_H && mouseX > LABEL_X && mouseX < controlRight()
                            && f.tooltip() != null) {
                        // 1.13.2.5：说明文本必须<b>按 \n 拆成多行</b>再交给 renderTooltip。
                        // 之前把整段塞进一个 Component.literal(...)：字面组件不会把 "\n" 当换行符，
                        // 于是配置里精心分好的每一行都挤成一长条（用户反馈"描述框内文本依然挤在一起"）。
                        java.util.List<net.minecraft.util.FormattedCharSequence> tooltipLines =
                                new java.util.ArrayList<>();
                        tooltipLines.add(Component.literal(f.displayName()).getVisualOrderText());
                        for (String part : f.tooltip().split("\\n")) {
                            tooltipLines.add(Component.literal(part).withStyle(ChatFormatting.GRAY)
                                    .getVisualOrderText());
                        }
                        g.renderTooltip(font, tooltipLines, mouseX, mouseY);
                    }
                }
            }
            if (rows.isEmpty()) {
                String text = lang(searching ? "config.mozzarella.no_result" : "config.mozzarella.empty");
                g.drawCenteredString(font, text, width / 2, TOP_BAR + 40, 0x666666);
            }
            g.disableScissor();

            // 右侧滚动拉条
            int max = maxScroll();
            if (max > 0) {
                int trackTop = TOP_BAR;
                int trackBottom = height - 22;
                int trackH = trackBottom - trackTop;
                int thumbH = thumbHeight(trackH);
                int thumbY = trackTop + (trackH - thumbH) * scroll / max;
                g.fill(width - 10, trackTop, width - 6, trackBottom, 0x66000000);
                g.fill(width - 10, thumbY, width - 6, thumbY + thumbH, 0xCCFFFFFF);
            }

            g.drawString(font, Component.translatable("config.mozzarella.hint"), 8, height - 12, 0x888888);
            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        // ---------------- 控件 ----------------

        /** 顶栏大类 tab（选中态金色下划线）。 */
        private final class TabButton extends Button {
            private final Group group;

            TabButton(int x, int y, int w, int h, Group group) {
                super(x, y, w, h, group.display(), b -> {
                    selectedGroup = group;
                    scroll = 0;
                    rebuildList();
                }, DEFAULT_NARRATION);
                this.group = group;
            }

            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                super.renderWidget(g, mouseX, mouseY, delta);
                if (group == selectedGroup) {
                    g.fill(getX(), getY() + getHeight() - 2, getX() + getWidth(), getY() + getHeight(), 0xFFFFD700);
                }
            }
        }

        /** 滑条（BoundedDiscrete int），消息实时显示当前值。 */
        private final class ConfigSlider extends AbstractSliderButton {
            private final FieldInfo f;

            ConfigSlider(int x, int y, int w, int h, FieldInfo f) {
                super(x, y, w, h, Component.empty(), sliderValue(f));
                this.f = f;
                updateMessage();
            }

            private static double sliderValue(FieldInfo f) {
                int v = (Integer) f.value();
                if (f.max <= f.min) {
                    return 0;
                }
                return (double) (v - f.min) / (f.max - f.min);
            }

            @Override
            protected void updateMessage() {
                setMessage(Component.translatable("config.mozzarella.current_value", f.value()));
            }

            @Override
            protected void applyValue() {
                int v = f.min + (int) Math.round(value * (f.max - f.min));
                if (!Integer.valueOf(v).equals(f.value())) {
                    f.setValue(v);
                    ConfigScreen.this.dirty = true;
                    f.refreshReset(); // 滑条不触发整表重建，直接刷新本行重置按钮
                }
            }
        }

        /** 组头：职业名左对齐，折叠三角右对齐。 */
        private static final class HeaderButton extends Button {
            private final String category;
            private final boolean open;

            HeaderButton(int x, int y, int w, int h, String category, boolean open, Runnable onClick) {
                super(x, y, w, h, Component.empty(), b -> onClick.run(), DEFAULT_NARRATION);
                this.category = category;
                this.open = open;
            }

            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xFF000000);
                int bg = isHovered() ? 0xFF3E3E3E : 0xFF2A2A2A;
                g.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1, bg);
                Font fnt = Minecraft.getInstance().font;
                g.drawString(fnt, categoryDisplay(category), getX() + 8, getY() + (getHeight() - 8) / 2, 0xFFFFFF);
                g.drawCenteredString(fnt, Component.literal(open ? "▼" : "▶"),
                        getX() + getWidth() - 12, getY() + (getHeight() - 8) / 2, 0xFFFFFF);
            }
        }

        /** 开关：开 = 绿色，关 = 红色（照旧版观感）。 */
        private static final class ToggleButton extends Button {
            private final FieldInfo f;

            ToggleButton(int x, int y, int w, int h, FieldInfo f, Runnable onToggle) {
                super(x, y, w, h, Component.empty(), b -> onToggle.run(), DEFAULT_NARRATION);
                this.f = f;
            }

            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                boolean on = Boolean.TRUE.equals(f.value());
                int bg = on ? 0xFF2E7D32 : 0xFFC62828;
                if (isHovered()) {
                    bg = on ? 0xFF388E3C : 0xFFE53935;
                }
                g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xFF000000);
                g.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1, bg);
                g.drawCenteredString(Minecraft.getInstance().font,
                        Component.translatable(on ? "config.mozzarella.on" : "config.mozzarella.off"),
                        getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, 0xFFFFFF);
            }
        }
    }

    // ==================== 调色子界面（自绘滑块，实时更新） ====================

    private static final class ColorPickerScreen extends Screen {

        private final Screen parent;
        private final FieldInfo field;
        private final java.util.function.IntConsumer onPick;
        private int red;
        private int green;
        private int blue;

        ColorPickerScreen(Screen parent, FieldInfo field, int argb, java.util.function.IntConsumer onPick) {
            super(Component.translatable("config.mozzarella.color_title"));
            this.parent = parent;
            this.field = field;
            this.onPick = onPick;
            this.red = (argb >> 16) & 0xFF;
            this.green = (argb >> 8) & 0xFF;
            this.blue = argb & 0xFF;
        }

        private int currentColor() {
            return (red << 16) | (green << 8) | blue;
        }

        @Override
        protected void init() {
            super.init();
            int cx = width / 2 - 110;
            int cy = height / 2 - 70;
            addRenderableWidget(new DragSlider(cx + 40, cy, 160, 20, "R", red, v -> red = v));
            addRenderableWidget(new DragSlider(cx + 40, cy + 30, 160, 20, "G", green, v -> green = v));
            addRenderableWidget(new DragSlider(cx + 40, cy + 60, 160, 20, "B", blue, v -> blue = v));
            addRenderableWidget(Button.builder(Component.translatable("config.mozzarella.color_ok"), b -> {
                        onPick.accept(currentColor());
                        onClose();
                    })
                    .bounds(cx + 120, cy + 96, 70, 20)
                    .build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                    .bounds(cx + 40, cy + 96, 70, 20)
                    .build());
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            renderBackground(g, mouseX, mouseY, delta);
            int cx = width / 2 - 110;
            int cy = height / 2 - 70;
            g.drawCenteredString(font, title, width / 2, cy - 20, 0xFFFFFF);
            g.fill(cx + 220, cy, cx + 240, cy + 100, 0xFF000000 | currentColor());
            g.drawString(font, "#" + String.format("%06X", currentColor()), cx + 220, cy + 106, 0xFFFFFF);
            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public void onClose() {
            Minecraft.getInstance().setScreen(parent);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        /** 自绘滑块：轨道 + 填充 + 圆钮 + 左侧实时数值，拖动/点击即时回调。
         *  热区向左扩到标签区、向右扩 20px——滑块拖到最左/最右边缘时，点边缘外侧仍能命中并归位。 */
        private static final class DragSlider extends AbstractWidget {
            private final java.util.function.IntConsumer setter;
            private final String label;
            private final int trackX;
            private final int trackW;
            private double value;
            private boolean dragging;

            DragSlider(int x, int y, int w, int h, String label, int start, java.util.function.IntConsumer setter) {
                super(x - 44, y, w + 64, h, Component.literal(label));
                this.label = label;
                this.setter = setter;
                this.trackX = x;
                this.trackW = w;
                this.value = start / 255.0;
            }

            private int current() {
                return (int) Math.round(value * 255);
            }

            private void setFromMouse(double mx) {
                value = Mth.clamp((mx - trackX) / trackW, 0.0, 1.0);
                setter.accept(current());
            }

            @Override
            public void onClick(double mx, double my) {
                setFromMouse(mx);
                dragging = true;
            }

            @Override
            public void onDrag(double mx, double my, double dx, double dy) {
                if (dragging) {
                    setFromMouse(mx);
                }
            }

            @Override
            public void onRelease(double mx, double my) {
                dragging = false;
            }

            @Override
            public void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {
            }

            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                int midY = getY() + getHeight() / 2;
                g.fill(trackX, midY - 1, trackX + trackW, midY + 1, 0xFF555555);
                g.fill(trackX, midY - 1, (int) (trackX + trackW * value), midY + 1, 0xFF4CAF50);
                int kx = (int) (trackX + trackW * value);
                g.fill(kx - 3, getY(), kx + 3, getY() + getHeight(), 0xFFFFFFFF);
                g.drawString(Minecraft.getInstance().font, label + ": " + current(), trackX - 40, getY() + 4, 0xFFFFFF);
            }
        }
    }
}
