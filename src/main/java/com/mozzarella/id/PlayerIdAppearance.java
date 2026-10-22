package com.mozzarella.id;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.PlayerIdSyncPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 玩家 ID 外观：名字前后的文字 + 三处（前缀 / ID / 后缀）各自的颜色、渐变与文字样式。
 *
 * <p>数据存在 {@code config/mozzarella_player_ids.json}（按 UUID，跨存档跨重启），
 * 由 {@link PlayerIdSyncPayload} 同步给客户端。</p>
 *
 * <h3>第 233 项（用户 2026/10/1）：整体重写为"三个位置各自一套样式"</h3>
 * <p>旧模型是"整体 {@code all} + 每段 {@code *Style} 覆盖"两层，命令那头也把很多概念混在一起；
 * 用户要求收口成三层命令 {@code /mzrl:id <目标> <位置> <行为>}，于是数据模型同步简化：</p>
 * <ul>
 *   <li>三个位置（{@code prefix} / {@code name} / {@code suffix}）<b>各有一份</b> {@link Appearance}，
 *       没有"整体默认值"这一层了；命令里的 {@code all} 只是"同时写三份"；</li>
 *   <li>颜色与渐变是<b>同一个槽位</b>：单色 {@link Appearance#single} 与渐变
 *       {@link Appearance#gradient} 互相重置，不叠加；</li>
 *   <li>渐变三选一：{@code static}（从头到尾铺一次）、{@code dynamic}（整体在颜色间循环缓动，
 *       与「小骑士三四 / 远野汉娜」职业名的颜色同一口径：{@value #CYCLE_MS} 毫秒一圈、线性插值）、
 *       {@code flowing}（颜色从前往后流动）；{@code dynamic} / {@code flowing} 还可以用
 *       {@code rainbow}（彩虹流动光，不给颜色、自动按色相循环）；</li>
 *   <li>样式开关：粗体 / 斜体 / 下划线 / <b>删除线</b>（第 274 项）/ <b>乱码</b>；
 *       <b>乱码对 name 段永不生效</b>（第 233 项 ID-5），删除线三处都能用。</li>
 * </ul>
 *
 * <p>旧的 {@code easing} / {@code speed} 由用户指定的写法一并作废：缓动与速度现在是固定预设
 * （动态 = 线性循环一圈 {@value #CYCLE_MS}ms、流动 = 同速平移）。</p>
 *
 * <h3>渲染的三条约束（沿用至今）</h3>
 * <ul>
 *   <li>前后缀文本里可以写内联样式码（{@code §c} / {@code &c}）：显式指定过的字符不参与渐变（第 25 项）；</li>
 *   <li>按<b>码点</b>上色（emoji 是一对代理字符，按 char 切会切出半个字，第 196 项）；</li>
 *   <li>显示位置只有 5 处（第 217 项）：Tab、记分板、准星注视、聊天发送者、头顶名牌。</li>
 * </ul>
 */
public final class PlayerIdAppearance {

    /** alpha.1 的专属队伍前缀；现在只用于清理遗留数据。 */
    public static final String LEGACY_TEAM_PREFIX = "mozz_id_";

    /** 没设颜色时的样子（原版白）。 */
    public static final int DEFAULT_COLOR = 0xFFFFFF;

    /** 文字长度上限（按码点算）。 */
    public static final int MAX_LEN = 32;

    /** 动态 / 流动的循环长度：与「小骑士三四 / 远野汉娜」职业名颜色一致（2 秒一圈、线性）。 */
    public static final int CYCLE_MS = 2000;

    /** 三个位置的键（命令字面量同名）。 */
    public static final String PREFIX = "prefix";
    public static final String NAME = "name";
    public static final String SUFFIX = "suffix";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<UUID, IdStyle> DATA = new LinkedHashMap<>();
    private static boolean loaded;

    /** 渐变的三种（第 233 项）。{@code NONE} = 没设渐变（此时看 {@link Appearance#single}）。 */
    public enum Gradient {
        NONE("none"), STATIC("static"), DYNAMIC("dynamic"), FLOWING("flowing");

        /** 命令里用的字面量 / 存盘用的字符串。 */
        public final String id;

        Gradient(String id) {
            this.id = id;
        }

        /** 解析命令参数或存盘字符串；认不出（含空）都当中没有渐变。 */
        public static Gradient byId(String name) {
            if (name == null) {
                return NONE;
            }
            String key = name.trim().toLowerCase(Locale.ROOT);
            return switch (key) {
                case "static" -> STATIC;
                case "dynamic" -> DYNAMIC;
                case "flowing" -> FLOWING;
                default -> NONE;
            };
        }
    }

    /**
     * 一个位置的样式（第 233 项：颜色与渐变是同一个槽位）。
     *
     * <p>字段都是 public，Gson 直接读写；客户端与"读旧存档"都靠这一组字段。</p>
     */
    public static final class Appearance {
        /** 单色；-1 = 未设。与 {@link #colors} / {@link #gradient} 互斥。 */
        public int single = -1;
        /** 渐变节点；null / 空 = 未设渐变。 */
        public List<Integer> colors;
        /** 渐变种类；{@link Gradient#NONE} = 没设渐变。 */
        public Gradient gradient = Gradient.NONE;
        /** 彩虹流动光（只有 dynamic / flowing 允许）。 */
        public boolean rainbow;
        public boolean bold;
        public boolean italic;
        public boolean underline;
        /**
         * 删除线（第 274 项，用户 2026/10/2："style 样式新增删除线"）。
         *
         * <p>与 {@link #bold} / {@link #italic} / {@link #underline} 完全同款：命令层是切换式，
         * 渲染层走 {@code Style#withStrikethrough(true)}；<b>不像 {@link #obfuscated} 那样排斥 name 段</b>
         * （用户只对乱码定了"ID 段不生效"，删除线三处都能用）。</p>
         */
        public boolean strikethrough;
        /** 乱码（{@code §k}）。对 name 段永不生效。 */
        public boolean obfuscated;

        /** 什么都没设。 */
        public boolean isDefault() {
            return single < 0 && gradient == Gradient.NONE
                    && !bold && !italic && !underline && !strikethrough && !obfuscated;
        }

        /** 有没有颜色 / 渐变（样式开关不算）。 */
        public boolean hasColor() {
            return single >= 0 || gradient != Gradient.NONE;
        }

        public Appearance copy() {
            Appearance a = new Appearance();
            a.single = single;
            a.colors = colors == null ? null : new ArrayList<>(colors);
            a.gradient = gradient;
            a.rainbow = rainbow;
            a.bold = bold;
            a.italic = italic;
            a.underline = underline;
            a.strikethrough = strikethrough;      // 第 274 项
            a.obfuscated = obfuscated;
            return a;
        }

        /** 写单色：把渐变顶掉（同一个槽位）。 */
        public void setColor(int rgb) {
            single = rgb & 0xFFFFFF;
            colors = null;
            gradient = Gradient.NONE;
            rainbow = false;
        }

        /** 写渐变：把单色顶掉。 */
        public void setGradient(Gradient kind, List<Integer> stops, boolean rainbow) {
            single = -1;
            gradient = kind;
            colors = stops == null ? null : new ArrayList<>(stops);
            this.rainbow = rainbow;
        }

        /** 清掉颜色与渐变（样式开关留着）。 */
        public void clearColor() {
            single = -1;
            colors = null;
            gradient = Gradient.NONE;
            rainbow = false;
        }

        /**
         * 有没有"渐变内容"（显式颜色节点，或彩虹流动光）。
         *
         * <p>第 233 项 ID-12 用：{@code gradient <方式>} 不带颜色时，要靠它判断
         * "该位置原本有没有渐变可保留"。</p>
         */
        public boolean hasGradientContent() {
            return (colors != null && !colors.isEmpty())
                    || (gradient != Gradient.NONE && rainbow);
        }

        /**
         * 只改渐变<b>方式</b>，渐变内容（颜色节点 / 彩虹）留着——static / dynamic / flowing
         * 本身就是一个互斥槽位（第 233 项 ID-12）。
         *
         * @return {@code false} = 该位置本来就没有渐变内容，调用方应报错（别清空、也别改）
         */
        public boolean changeGradientKind(Gradient kind) {
            if (kind == null || kind == Gradient.NONE || !hasGradientContent()) {
                return false;
            }
            gradient = kind;
            single = -1;                 // 颜色与渐变同一个槽位：渐变在，单色就不该在
            return true;
        }

        /** 清掉全部样式开关。 */
        public void clearStyles() {
            bold = false;
            italic = false;
            underline = false;
            strikethrough = false;                // 第 274 项：别忘了它，否则 clear 之后删除线还留着
            obfuscated = false;
        }

        /** 全部清空（这个位置回到默认）。 */
        public void clearAll() {
            clearColor();
            clearStyles();
        }
    }

    /** 一名玩家的外观设置：三个位置各一份。 */
    public static final class IdStyle {
        /**
         * 玩家名（第 251 项，用户 2026/10/2）：记分板那类"按名字取样式"的地方，
         * 玩家不在线也要能看到他的 ID 样式，所以名字要跟着样式一起存、一起同步。
         * 旧存档里没有这个字段 → 空串，快照时会去档案缓存里补。
         */
        public String name = "";
        /** 前缀文本：<b>原版文本组件 JSON</b>（第 249 项；旧存档里的裸文本会在读盘时迁移成 JSON）。 */
        public String prefix = "";
        /** 后缀文本：同上。 */
        public String suffix = "";
        public Appearance prefixStyle = new Appearance();
        public Appearance nameStyle = new Appearance();
        public Appearance suffixStyle = new Appearance();

        // 解析缓存：不进存盘、不进线格式（Gson 会跳过 transient）。
        private transient String prefixSrc;
        private transient Component prefixParsed;
        private transient String suffixSrc;
        private transient Component suffixParsed;

        public boolean isEmpty() {
            return prefix.isEmpty() && suffix.isEmpty()
                    && prefixStyle.isDefault() && nameStyle.isDefault() && suffixStyle.isDefault();
        }

        /**
         * 取某个位置的样式。
         *
         * <p>五个显示挂钩（Tab / 记分板 / 名牌 / 准星 / 聊天）都调用这个方法，
         * 第 233 项特意保持签名不变，它们一行都不用改。</p>
         */
        public Appearance forPart(String part) {
            return switch (part == null ? "" : part) {
                case PREFIX -> prefixStyle;
                case SUFFIX -> suffixStyle;
                default -> nameStyle;
            };
        }

        /** 取某个位置的文本（只有前缀与后缀有文字；返回的是<b>组件 JSON</b>）。 */
        public String textOf(String part) {
            return switch (part == null ? "" : part) {
                case PREFIX -> prefix;
                case SUFFIX -> suffix;
                default -> "";
            };
        }

        /** 取某个位置的文本<b>组件</b>（带解析缓存，渲染路径每帧都会调）。 */
        public Component textComponent(String part) {
            if (PREFIX.equals(part)) {
                if (prefixParsed == null || !java.util.Objects.equals(prefixSrc, prefix)) {
                    prefixSrc = prefix;
                    prefixParsed = PlayerIdAppearance.decodeText(prefix);
                }
                return prefixParsed;
            }
            if (SUFFIX.equals(part)) {
                if (suffixParsed == null || !java.util.Objects.equals(suffixSrc, suffix)) {
                    suffixSrc = suffix;
                    suffixParsed = PlayerIdAppearance.decodeText(suffix);
                }
                return suffixParsed;
            }
            return Component.empty();
        }

        /** 取某个位置的<b>可见文字</b>（预览 / 长度判断 / 摘要用）。 */
        public String visibleTextOf(String part) {
            return textComponent(part).getString();
        }

        /** 写某个位置的文字（传的是 JSON 字符串；name 段忽略）。 */
        public void setText(String part, String text) {
            switch (part == null ? "" : part) {
                case PREFIX -> {
                    prefix = text == null ? "" : text;
                    prefixSrc = null;
                    prefixParsed = null;
                }
                case SUFFIX -> {
                    suffix = text == null ? "" : text;
                    suffixSrc = null;
                    suffixParsed = null;
                }
                default -> { }
            }
        }

        /** 写某个位置的文字（组件形态：编码成 JSON 存下来）。 */
        public void setText(String part, Component text) {
            setText(part, text == null ? "" : PlayerIdAppearance.encodeText(text));
        }

        /** 这个位置"有事可清"吗（命令里给 clear 做提示用）。 */
        public boolean hasAnything(String part) {
            return !visibleTextOf(part).isEmpty() || !forPart(part).isDefault();
        }

        /** 深拷贝（第 238 项的"显示层强制前缀"要用副本，别动存储里那份）。 */
        public IdStyle copy() {
            IdStyle out = new IdStyle();
            out.name = name;
            out.prefix = prefix;
            out.suffix = suffix;
            out.prefixStyle = prefixStyle.copy();
            out.nameStyle = nameStyle.copy();
            out.suffixStyle = suffixStyle.copy();
            return out;
        }
    }

    private PlayerIdAppearance() {
    }

    // ==================== 读写 ====================

    /**
     * 取这名玩家<b>用于显示</b>的外观。
     *
     * <p>第 238 项（用户 10/1）：如果他是"每月小脑榜"的榜一，这里会把前缀<b>在显示层</b>换成
     * {@link com.mozzarella.scoreboard.PigLeaderboard#TOP_PREFIX}——他自己设的前缀仍然存在、
     * 也仍然能改，只是不显示（返回的是副本，不动存储里那份）。</p>
     *
     * <p><b>2026/10/3</b>：榜一判定改成<b>认名字</b>（{@code TopPigState#isTopPigName}），
     * 因为同一个名字在 {@code usercache.json} 里可能有好几条不同 UUID，按 UUID 判会漏。</p>
     */
    public static IdStyle of(UUID player) {
        return of(player, null);
    }

    /**
     * 同上，但调用方<b>顺手把玩家名给我们</b>（聊天的发送者、命令预览这些地方都有）。
     *
     * <p>名字有两个用处（2026/10/3）：① 按 UUID 查不到记录时按名字兜底——玩家的 UUID 会随
     * "离线 v3 / 正版 v4"变化，而记录是用他<b>当时</b>那个 UUID 存的，不认名字就会出现
     * "ID 与后缀样式全没了"；② 判定他是不是榜一。</p>
     */
    public static IdStyle of(UUID player, String nameHint) {
        load();
        IdStyle stored = DATA.get(player);
        if (stored == null && nameHint != null && !nameHint.isEmpty()) {
            stored = byName(nameHint);
        }
        boolean top = com.mozzarella.scoreboard.TopPigState.isTopPig(player)
                || (stored != null && com.mozzarella.scoreboard.TopPigState.isTopPigName(stored.name))
                || com.mozzarella.scoreboard.TopPigState.isTopPigName(nameHint);
        if (!top) {
            return stored;
        }
        IdStyle forced = stored == null ? new IdStyle() : stored.copy();
        forced.prefix = com.mozzarella.scoreboard.PigLeaderboard.TOP_PREFIX;
        // 第 253 项（用户 2026/10/2）：这个前缀"固定为单色"（颜色写在 JSON 里），
        // 所以把他自己那份前缀的颜色/渐变/开关覆盖<b>清空</b>——否则他的渐变会盖到小猪粉上面。
        forced.prefixStyle.clearAll();
        return forced;
    }

    /**
     * 按<b>玩家名</b>取记录（2026/10/3）。
     *
     * <p>名字是稳定的身份，UUID 不是——同一个名字可能存着好几条记录（离线的、正版的），
     * 谁也不知道玩家这次上线用的是哪一条。所以按名字找到就用它，多条时取"非空的那份"。</p>
     */
    public static IdStyle byName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        load();
        IdStyle found = null;
        for (IdStyle s : DATA.values()) {
            if (s != null && name.equals(s.name)) {
                if (!s.isEmpty()) {
                    return s;
                }
                if (found == null) {
                    found = s;
                }
            }
        }
        return found;
    }

    public static IdStyle getOrCreate(UUID player) {
        load();
        return DATA.computeIfAbsent(player, id -> new IdStyle());
    }

    /**
     * 取这名玩家<b>编辑用</b>的记录（2026/10/3）：先按 UUID 找，找不到就<b>按名字</b>找，
     * 找到之后**把这条记录迁到当前 UUID**；都没有才新建。
     *
     * <p>为什么需要迁：玩家的 UUID 不是稳定身份（离线 v3 / 正版 v4 / 启动器生成值，同名可能有好几条），
     * 记录是用他<b>当时</b>那个 UUID 存的。原来编辑直接 {@code getOrCreate(当前UUID)} 会这样：
     * 当前 UUID 下新建一条空记录、改动只写到这条上，而他原来那份（彩虹之类）留在旧 UUID 名下——
     * 于是"改完之后样式少了一截"，而且同一名字从此有两条记录。
     * 迁过来之后：改动落在原来那份上、旧键删掉、同步包的键与这次上线一致，后面就不会再各查各的了。</p>
     *
     * <p>读路径（{@code of} / {@code byName}）只按名字兜底查、<b>不</b>动数据；只有"真的要改"才走这里。</p>
     */
    public static IdStyle styleForEdit(ServerPlayer player) {
        if (player == null) {
            return new IdStyle();
        }
        load();
        String name = player.getGameProfile() == null ? null : player.getGameProfile().getName();
        IdStyle found = DATA.get(player.getUUID());
        if (found == null && name != null && !name.isEmpty()) {
            UUID other = null;
            for (Map.Entry<UUID, IdStyle> e : DATA.entrySet()) {
                if (e.getValue() != null && name.equals(e.getValue().name)) {
                    other = e.getKey();
                    break;
                }
            }
            if (other != null) {
                found = DATA.remove(other);
                DATA.put(player.getUUID(), found);        // 迁到当前 UUID（旧键删掉，不留同名的第二条）
                save();
                MozzarellaMod.LOGGER.info("[ID] moved {}'s record from {} to {}",
                        name, other, player.getUUID());
            }
        }
        if (found == null) {
            found = new IdStyle();
            DATA.put(player.getUUID(), found);
        }
        return found;
    }

    /**
     * 第 251 项（用户 2026/10/2）：把玩家名记到他的样式上。
     *
     * <p>记分板那类地方只给得出登录名，玩家离线后不在在线列表里——名字存下来（并随样式同步给
     * 客户端）之后，"玩家不在线也看得见 ID 样式"才成立，和原版队伍一个道理。</p>
     *
     * <p>只有"已经设过样式"的玩家才更新；名字没变就不写盘。</p>
     */
    public static void rememberName(ServerPlayer player) {
        if (player == null || player.getGameProfile() == null) {
            return;
        }
        String name = player.getGameProfile().getName();
        if (name == null || name.isEmpty()) {
            return;
        }
        load();
        IdStyle style = DATA.get(player.getUUID());
        if (style == null || name.equals(style.name)) {
            return;
        }
        style.name = name;
        save();
    }

    public static void remove(UUID player) {
        load();
        DATA.remove(player);
        save();
    }

    /**
     * 删掉这名玩家的记录——<b>UUID 与名字一起删</b>（2026/10/3 用户：{@code all clear} 之后要"视作没有值"）。
     *
     * <p>为什么不能只按 UUID 删：玩家的 UUID <b>不是稳定身份</b>——同一个名字在 {@code usercache.json}
     * 里可能有好几条（离线 v3 / 正版 v4 / 启动器生成值），ID 记录是用他<b>当时</b>那个 UUID 存的。
     * 于是"记录在 A 名下、他这次上线是 B"：{@code remove(B)} 什么都没删掉，
     * 而显示层今天起会<b>按名字兜底</b>把他又查出来——清空之后样式照旧显示、
     * 队伍样式也照旧被我们盖住（用户报的"全部清空后队伍原值出不来"就是这个）。</p>
     *
     * <p>所以清空一律按名字兜底再删一遍：名字唯一标识一名玩家，删掉同名的那几条正是本意。
     * 一条都没删掉时<b>不写盘</b>（避免无意义的落盘）。</p>
     */
    public static void remove(ServerPlayer player) {
        if (player == null) {
            return;
        }
        load();
        boolean changed = DATA.remove(player.getUUID()) != null;
        String name = player.getGameProfile() == null ? null : player.getGameProfile().getName();
        if (name != null && !name.isEmpty()) {
            changed |= DATA.values().removeIf(s -> s != null && name.equals(s.name));
        }
        if (changed) {
            save();
        }
    }

    /** 存盘（新格式：三个位置各一份样式）。 */
    public static void save() {
        Path path = file();
        Map<String, IdStyle> raw = new LinkedHashMap<>();
        for (Map.Entry<UUID, IdStyle> e : DATA.entrySet()) {
            raw.put(e.getKey().toString(), e.getValue());
        }
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(raw, writer);
            }
        } catch (IOException ex) {
            MozzarellaMod.LOGGER.warn("Failed to write player id file", ex);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mozzarella_player_ids.json");
    }

    /**
     * 读盘。第 233 项：**宽松解析**——只认新字段，旧文件（{@code all} / {@code *Style} /
     * {@code easing} / {@code speed}）不会抛异常；能迁移的顺手迁移（见 {@link #parseStyle}）。
     */
    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root == null || !root.isJsonObject()) {
                return;
            }
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
                try {
                    if (!e.getValue().isJsonObject()) {
                        continue;
                    }
                    UUID id = UUID.fromString(e.getKey());
                    IdStyle style = parseStyle(e.getValue().getAsJsonObject());
                    if (!style.isEmpty()) {
                        DATA.put(id, style);
                    }
                } catch (RuntimeException ignored) {
                    // 坏 UUID / 坏条目：跳过这一条，别让整份文件读不进来
                }
            }
        } catch (IOException | JsonParseException ex) {
            MozzarellaMod.LOGGER.warn("Failed to read player id file", ex);
        }
    }

    /** 一条记录 → {@link IdStyle}；兼容旧格式（{@code all} 展开到三个位置）。 */
    private static IdStyle parseStyle(JsonObject o) {
        IdStyle style = new IdStyle();
        style.name = optString(o, "name", "");                       // 第 251 项
        style.prefix = migrateText(optString(o, "prefix", ""));       // 第 249 项
        style.suffix = migrateText(optString(o, "suffix", ""));
        boolean hasParts = o.has("prefixStyle") || o.has("nameStyle") || o.has("suffixStyle");
        if (hasParts) {
            style.prefixStyle = parseAppearance(asObject(o.get("prefixStyle")), false);
            style.nameStyle = parseAppearance(asObject(o.get("nameStyle")), true);
            style.suffixStyle = parseAppearance(asObject(o.get("suffixStyle")), false);
        } else if (o.has("all")) {
            // 旧格式：只有"整体 all" → 展开成三份，用户的旧外观不会因为升级消失
            Appearance all = parseAppearance(asObject(o.get("all")), false);
            style.prefixStyle = all.copy();
            style.nameStyle = all.copy();
            style.nameStyle.obfuscated = false;
            style.suffixStyle = all.copy();
        }
        return style;
    }

    private static JsonObject asObject(JsonElement e) {
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    /**
     * 旧存档里的<b>裸文本</b> → 组件 JSON（第 249 项"平滑过渡"用）。
     *
     * <p>已经是 JSON 的（以 <code>{</code> / <code>[</code> / <code>"</code> 开头）原样留下；
     * 否则按 {@code §} / {@code &} 样式码转成组件再编码——旧档里存的 {@code "§d[最🐷之人] "}
     * 于是变成一个真正的组件，之后的行数样式覆盖照常工作。</p>
     */
    private static String migrateText(String stored) {
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        if (looksLikeJson(stored)) {
            return stored;
        }
        return encodeText(legacyInlineToComponent(stored));
    }

    /**
     * 一份样式 → {@link Appearance}。
     *
     * <p>新字段直接读；老字段（{@code colors} 单元素 = 单色、多元素 = 静态渐变，{@code speed > 0} = 流动）
     * 也认，方便老存档平滑过渡。</p>
     */
    private static Appearance parseAppearance(JsonObject o, boolean namePart) {
        Appearance a = new Appearance();
        if (o == null) {
            return a;
        }
        List<Integer> stops = new ArrayList<>();
        JsonElement colors = o.get("colors");
        if (colors != null && colors.isJsonArray()) {
            for (JsonElement c : colors.getAsJsonArray()) {
                try {
                    stops.add(c.getAsInt() & 0xFFFFFF);
                } catch (RuntimeException ignored) {
                    // 坏节点跳过
                }
            }
        }
        boolean hasNewColor = o.has("single") || o.has("gradient");
        if (hasNewColor) {
            if (o.has("single")) {
                try {
                    int v = o.get("single").getAsInt();
                    if (v >= 0) {
                        a.single = v & 0xFFFFFF;
                    }
                } catch (RuntimeException ignored) {
                    // 坏值当没设
                }
            }
            if (o.has("gradient")) {
                a.gradient = Gradient.byId(optString(o, "gradient", ""));
            }
            a.rainbow = optBoolean(o, "rainbow");
            if (!stops.isEmpty()) {
                a.colors = stops;
            }
        } else if (!stops.isEmpty()) {
            // 老格式迁移：1 个 = 单色；多个 = 渐变（speed > 0 视为流动，否则静态）
            if (stops.size() == 1) {
                a.single = stops.get(0);
            } else {
                a.colors = stops;
                a.gradient = optDouble(o, "speed") > 0 ? Gradient.FLOWING : Gradient.STATIC;
            }
        }
        a.bold = optBoolean(o, "bold");
        a.italic = optBoolean(o, "italic");
        a.underline = optBoolean(o, "underline");
        // 第 274 项：键名照 bold / italic / underline 的风格（存盘字段名 = 命令字面量名）
        a.strikethrough = optBoolean(o, "strikethrough");
        a.obfuscated = optBoolean(o, "obfuscated");
        if (namePart) {
            // 2026/10/3（用户）：**name 段只能染色，样式开关一律清掉**（原来只清乱码，第 233 项 ID-5）。
            // 这样旧存档里已经设过的粗体/斜体等不会继续生效——它们会把宿主按身份给的样式
            //（例如原版给旁观者在 Tab 里加的斜体）顶掉，旁观者就分不出来了。
            clearFlags(a);
        }
        if (a.gradient == Gradient.NONE) {
            a.rainbow = false;                                     // 没渐变就没有"彩虹"一说
        }
        return a;
    }

    /**
     * 把一个样式的**全部开关**关掉（颜色 / 渐变 / 彩虹不动）。
     *
     * <p>给 name 段用：ID 只允许染色。命令层直接拒绝、存盘读入与同步包解码都过这一道。</p>
     */
    public static void clearFlags(Appearance a) {
        if (a == null) {
            return;
        }
        a.bold = false;
        a.italic = false;
        a.underline = false;
        a.strikethrough = false;
        a.obfuscated = false;
    }

    private static String optString(JsonObject o, String key, String fallback) {
        JsonElement e = o.get(key);
        try {
            return e == null || e.isJsonNull() ? fallback : e.getAsString();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private static boolean optBoolean(JsonObject o, String key) {
        JsonElement e = o.get(key);
        try {
            return e != null && !e.isJsonNull() && e.getAsBoolean();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static double optDouble(JsonObject o, String key) {
        JsonElement e = o.get(key);
        try {
            return e == null || e.isJsonNull() ? 0.0 : e.getAsDouble();
        } catch (RuntimeException ex) {
            return 0.0;
        }
    }

    // ==================== 应用与同步 ====================

    /** 改完外观后清掉旧版专属队伍（若有）并把样式同步给所有人。 */
    public static void apply(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server != null) {
            cleanupLegacyTeams(server, player);
            broadcast(server);
        }
    }

    /**
     * 清掉 1.14.0.0-alpha.1 留下的专属队伍（{@code mozz_id_*}）。
     *
     * <p><b>只从"自己确实在的那个队"里退出来</b>：原版 {@code Scoreboard#removePlayerFromTeam}
     * 在玩家不在该队时会抛 {@code IllegalStateException}（2026-09-27 的崩溃就是这么来的）。</p>
     */
    public static void cleanupLegacyTeams(MinecraftServer server, ServerPlayer player) {
        if (server == null) {
            return;
        }
        var scoreboard = server.getScoreboard();
        String name = player == null ? null : player.getScoreboardName();
        for (var team : List.copyOf(scoreboard.getPlayerTeams())) {
            if (team.getName() == null || !team.getName().startsWith(LEGACY_TEAM_PREFIX)) {
                continue;
            }
            if (name != null && team.getPlayers().contains(name)) {
                scoreboard.removePlayerFromTeam(name, team);
            }
            if (team.getPlayers().isEmpty()) {
                scoreboard.removePlayerTeam(team);
            }
        }
    }

    /**
     * 扫掉整个世界里的遗留专属队伍（{@code mozz_id_*}）——服务器启动时调一次。
     *
     * <p>队伍颜色会影响<b>轮廓（发光）颜色</b>，所以老存档里也不能残留这类队伍。</p>
     */
    public static void purgeLegacyTeams(MinecraftServer server) {
        if (server == null) {
            return;
        }
        var scoreboard = server.getScoreboard();
        int purged = 0;
        for (var team : List.copyOf(scoreboard.getPlayerTeams())) {
            if (team.getName() == null || !team.getName().startsWith(LEGACY_TEAM_PREFIX)) {
                continue;
            }
            for (String member : List.copyOf(team.getPlayers())) {
                scoreboard.removePlayerFromTeam(member, team);
            }
            scoreboard.removePlayerTeam(team);
            purged++;
        }
        if (purged > 0) {
            MozzarellaMod.LOGGER.info("Purged {} legacy mozzarella id team(s)", purged);
        }
    }

    /** 把全部样式推给所有在线玩家。 */
    public static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        PlayerIdSyncPayload packet = snapshot();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer p : players) {
            ServerPlayNetworking.send(p, packet);
        }
        // 第 273 项的排查日志（低频：只在"进服 / 样式变化 / 开局"这类时刻各打一行）：
        // 单机没开局域网时这里的人数会是 0——那正是"ID 样式在记分板等处全丢"的直接原因
        // （下面 scheduleResync 的注释里有完整根因）；写了人数，用户一看日志就知道"发了没有"。
        MozzarellaMod.LOGGER.info("[ID] broadcast: {} entries -> {} player(s)",
                packet.entries().size(), players.size());
    }

    /** 只发给一个玩家（加入时用）。 */
    public static void sendTo(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PlayerIdSyncPayload packet = snapshot();
        ServerPlayNetworking.send(player, packet);
        // 第 273 项：JOIN 时单独补给他的那份——日志里能看到这条就说明"至少发给本人了"
        MozzarellaMod.LOGGER.info("[ID] sent to {}: {} entries",
                player.getGameProfile().getName(), packet.entries().size());
    }

    // ==================== 第 273 项：进服后的延迟补发（单机同步兜底） ====================

    /**
     * 第 273 项（用户 2026/10/2 实测"没开局域网的**单机**世界里，ID 样式在记分板等处全丢"）：
     * <b>进服后延迟补发</b>的倒计时（UUID → 剩余刻数）。
     *
     * <h4>根因（不是猜的，见下）</h4>
     * <p>{@code ServerPlayConnectionEvents.JOIN} 触发得<b>比"玩家进玩家列表"还早</b>：
     * Fabric 把它挂在 {@code PlayerList#placeNewPlayer} 里"构造 {@code ClientboundPlayerAbilitiesPacket}
     * 之前"（运行期 jar {@code fabric-networking-api-v1-0.116.13} 的
     * {@code PlayerManagerMixin.handlePlayerConnection}：{@code method=["onPlayerConnect"]}、
     * {@code target=".../PlayerAbilitiesS2CPacket;<init>"}），而原版把玩家加进
     * {@code PlayerList#players} 是在那之后（1.21.1 字节码：abilities 在偏移 431、
     * {@code players.add} 在偏移 664）。</p>
     *
     * <p>于是 JOIN 里那次 {@link #broadcast} 遍历 {@code getPlayerList().getPlayers()} 时
     * <b>不包含刚进来的这位</b>：</p>
     * <ul>
     *   <li><b>单机（集成服务端、没开局域网）</b>：全场只有他一个人 → 收件人是空列表 →
     *       <b>一个包都没发出去</b>；而"没开对局"时也不会走 {@code OnGameStarted} 那条广播，
     *       于是客户端 {@code PlayerIdClientCache} 一直是空的 → Tab / 记分板 / 名牌 / 准星
     *       四处一起没样式（聊天栏不受影响，它读的是服务端自己那份）；</li>
     *   <li><b>多人服 / 开局域网</b>：别人早就在列表里，所以"至少别人能收到"；而他自己的缓存
     *       要等<b>下一个人进服</b>（那一次广播才包含他）或开局/改样式时才被填上——
     *       这就是"服务器上看着正常"的原因。</li>
     * </ul>
     *
     * <h4>写法</h4>
     * <p>照 {@code VersionCheck} 那套：{@link #scheduleResync} 记一笔，之后每刻递减，
     * 到点补一次全量广播（2 秒足够躲开"进服那一瞬客户端还没准备好"）。玩家中途退出
     * （{@code getPlayer} 拿不到人）就把这一项丢掉。</p>
     */
    private static final Map<UUID, Integer> RESYNC_PENDING = new HashMap<>();

    /** 第 273 项：进服后等多少刻再补发（40 刻 = 2 秒）。 */
    public static final int RESYNC_DELAY_TICKS = 40;

    /** 第 273 项：给这名玩家排一次"进服后补发"（{@code MozzarellaMod} 的 JOIN 里调）。 */
    public static void scheduleResync(ServerPlayer player) {
        if (player != null) {
            RESYNC_PENDING.put(player.getUUID(), RESYNC_DELAY_TICKS);
        }
    }

    /**
     * 第 273 项：每刻推进补发倒计时（在 {@code MozzarellaMod} 里挂 {@code END_SERVER_TICK}）。
     *
     * <p>到点时人还在就补一次<b>全量广播</b>（不只是发给他：这样"所有人都拿着最新一份"，
     * 也顺便覆盖了"他这份名字刚被 rememberName 补上"的情况）；人走了就丢掉这一项，不占内存。</p>
     */
    public static void serverTick(MinecraftServer server) {
        if (server == null || RESYNC_PENDING.isEmpty()) {
            return;
        }
        RESYNC_PENDING.entrySet().removeIf(entry -> {
            if (entry.setValue(entry.getValue() - 1) > 0) {
                return false;                       // 还没到点
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                return true;                        // 中途退出了：丢掉，别留个死项
            }
            // 此刻他**已经在玩家列表里**了（placeNewPlayer 早跑完了），所以这次广播一定包含他
            MozzarellaMod.LOGGER.info("[ID] resync {} ticks after {} joined",
                    RESYNC_DELAY_TICKS, player.getGameProfile().getName());
            broadcast(server);
            return true;
        });
    }

    /**
     * 打一份完整快照（全部玩家的样式 + 榜一），用于同步。
     *
     * <p><b>第 273 项（用户 2026/10/2）：这里改成 public</b>——客户端 {@code PlayerIdClientCache}
     * 的"单机兜底"会<b>直接调它</b>（单机时服务端与客户端在同一个 JVM 里，那份数据就在手边，
     * 走网络反而可能丢），所以不能再是 private。</p>
     */
    public static PlayerIdSyncPayload snapshot() {
        load();
        List<PlayerIdSyncPayload.Entry> entries = new ArrayList<>();
        for (Map.Entry<UUID, IdStyle> e : DATA.entrySet()) {
            IdStyle s = e.getValue();
            if (s == null || s.isEmpty()) {
                continue;
            }
            // 第 251 项：旧存档 / 没记过名字的条目，趁他这次在线补记一下
            String name = s.name == null ? "" : s.name;
            entries.add(new PlayerIdSyncPayload.Entry(e.getKey(), name, s.prefix, s.suffix,
                    toAppearance(s.prefixStyle), toAppearance(s.nameStyle), toAppearance(s.suffixStyle)));
        }
        // 第 238 项：把"每月小脑榜"的榜首们（2026/10/14 起并列第一全算）也同步过去，
        // 客户端据此强制前缀。
        return new PlayerIdSyncPayload(entries,
                List.copyOf(com.mozzarella.scoreboard.TopPigState.topPigs()),
                List.copyOf(com.mozzarella.scoreboard.TopPigState.topPigNames()));
    }

    private static PlayerIdSyncPayload.Appearance toAppearance(Appearance a) {
        return new PlayerIdSyncPayload.Appearance(a.single,
                a.colors == null ? List.of() : new ArrayList<>(a.colors),
                a.gradient == null ? Gradient.NONE.id : a.gradient.id,
                a.rainbow, a.bold, a.italic, a.underline, a.strikethrough, a.obfuscated);
    }

    /** 客户端缓存反序列化用。 */
    public static Appearance fromAppearance(PlayerIdSyncPayload.Appearance a) {
        Appearance out = new Appearance();
        if (a == null) {
            return out;
        }
        out.single = a.single();
        out.colors = a.colors() == null || a.colors().isEmpty() ? null : new ArrayList<>(a.colors());
        out.gradient = Gradient.byId(a.gradient());
        out.rainbow = a.rainbow();
        out.bold = a.bold();
        out.italic = a.italic();
        out.underline = a.underline();
        out.strikethrough = a.strikethrough();       // 第 274 项
        out.obfuscated = a.obfuscated();
        return out;
    }

    // ==================== 文本渲染 ====================

    /** 展开后的一小段文字 + 它自己的样式（第 249 项：逐字符上色时用）。 */
    private record Piece(String text, Style style) {
    }

    /**
     * <b>覆盖层</b>叠加：颜色 / 渐变 / 开关叠在基底组件上，清空覆盖就完好回到基底
     * （第 249 项，用户 2026/10/2）。
     *
     * <p>用户口径："{@code set} 输入的会作为样式基底，{@code color} / {@code gradient} / {@code style}
     * 只作覆盖；若清空对应样式时，会完好复原 {@code set} 输入的样式"。
     * 于是基底<b>从不被改写</b>（存的就是原版组件 JSON），这里只在渲染那一刻把覆盖叠上去：</p>
     * <ol>
     *   <li><b>没有任何覆盖</b>（覆盖层是默认值）→ <b>原样返回基底</b>：逐字符颜色、多种样式、
     *       冒号里的每个字段全部保留，一格都不动；</li>
     *   <li><b>只有单色 / 开关</b>（没有渐变）→ 每个字段各自覆盖：覆盖里设过的字段盖住基底，
     *       没设的字段照旧用基底自己的（{@link Style#applyTo(Style)} 就是"接收者优先、缺的用另一个补"）。
     *       基底是"素"的（玩家名那种纯 literal，占绝大多数）时走更省的父样式继承写法，结果等价；</li>
     *   <li><b>带渐变</b> → 渐变必须逐字符算（原版组件做不到），于是把基底展开成"每段文字 + 自带样式"
     *       再逐字符上色；展开时每段都带着它自己的样式，所以基底的其它样式同样不会丢。</li>
     * </ol>
     *
     * @param allowObfuscated {@code false} = 不允许乱码（ID 段专用，第 233 项 ID-5）
     */
    public static Component applyOverride(Component base, Appearance a, boolean allowObfuscated) {
        Component text = base == null ? Component.empty() : base;
        if (a == null) {
            return text;
        }
        boolean hasGradient = a.gradient != null && a.gradient != Gradient.NONE;
        if (hasGradient) {
            return gradientize(text, a, allowObfuscated);
        }
        Style override = overrideStyle(a, allowObfuscated);
        if (override.isEmpty()) {
            return text;                     // 没有覆盖：基底一格不动
        }
        if (text.getSiblings().isEmpty() && text.getStyle().isEmpty()) {
            // 基底"素"：挂一层父样式即可（和逐字段覆盖等价，省一次展开）
            return Component.empty().withStyle(override).append(text);
        }
        return reStyle(text, override);
    }

    /** 覆盖层里设过的字段（没设的字段留空 = 不覆盖基底）。 */
    private static Style overrideStyle(Appearance a, boolean allowObfuscated) {
        Style override = Style.EMPTY;
        if (a.single >= 0) {
            override = override.withColor(a.single & 0xFFFFFF);
        }
        if (a.bold) {
            override = override.withBold(true);
        }
        if (a.italic) {
            override = override.withItalic(true);
        }
        if (a.underline) {
            override = override.withUnderlined(true);
        }
        // 第 274 项：删除线（渲染侧就是这一句；三处位置都走这里，name 段也一样生效）
        if (a.strikethrough) {
            override = override.withStrikethrough(true);
        }
        if (allowObfuscated && a.obfuscated) {
            override = override.withObfuscated(true);
        }
        return override;
    }

    /**
     * 逐字段覆盖（基底自带样式时）：每个字符的样式与覆盖合并，<b>覆盖里设过的字段赢</b>，
     * 其余（基底自己的其它颜色 / 样式 / 点击事件 / 悬停提示）原样留着。
     */
    private static Component reStyle(Component base, Style override) {
        List<Piece> pieces = new ArrayList<>();
        flatten(base, Style.EMPTY, pieces);
        MutableComponent out = Component.empty();
        for (Piece p : pieces) {
            out.append(Component.literal(p.text()).withStyle(override.applyTo(p.style())));
        }
        return out;
    }

    /** 带渐变的覆盖：逐字符上色（基底每段保留自己的其它样式，颜色被渐变顶掉）。 */
    private static Component gradientize(Component base, Appearance a, boolean allowObfuscated) {
        List<Piece> pieces = new ArrayList<>();
        flatten(base, Style.EMPTY, pieces);
        int total = 0;
        for (Piece p : pieces) {
            total += p.text().codePointCount(0, p.text().length());
        }
        MutableComponent out = Component.empty();
        float phase = phase(a);
        int unit = 0;
        for (Piece p : pieces) {
            String t = p.text();
            for (int i = 0; i < t.length(); ) {
                int cp = t.codePointAt(i);
                int step = Character.charCount(cp);
                Style st = p.style().withColor(colorAt(a, (unit + 0.5f) / Math.max(1, total), phase));
                if (a.bold) {
                    st = st.withBold(true);
                }
                if (a.italic) {
                    st = st.withItalic(true);
                }
                if (a.underline) {
                    st = st.withUnderlined(true);
                }
                // 第 274 项：带渐变的逐字符路径也要跟上（否则"删除线 + 渐变"就只有渐变生效）
                if (a.strikethrough) {
                    st = st.withStrikethrough(true);
                }
                if (allowObfuscated && a.obfuscated) {
                    st = st.withObfuscated(true);
                }
                out.append(Component.literal(new String(Character.toChars(cp))).withStyle(st));
                i += step;
                unit++;
            }
        }
        return out;
    }

    /**
     * 把组件展开成"逐段文字 + 样式"。
     *
     * <p>样式按父子继承（子节点显式指定的字段优先）；节点的"自己那段文字"用
     * {@code getString()} 减去各子节点的文字得到——这样 {@code {"text":"a","extra":[…]}}
     * 与 {@code ["a","b"]} 两种写法都对，也不必依赖内部的 record 访问器。</p>
     */
    private static void flatten(Component c, Style inherited, List<Piece> out) {
        Style st = c.getStyle().applyTo(inherited);
        List<Component> siblings = c.getSiblings();
        String own = c.getString();
        if (!siblings.isEmpty()) {
            StringBuilder kids = new StringBuilder();
            for (Component child : siblings) {
                kids.append(child.getString());
            }
            String k = kids.toString();
            if (!k.isEmpty() && own.endsWith(k)) {
                own = own.substring(0, own.length() - k.length());
            }
        }
        if (!own.isEmpty()) {
            out.add(new Piece(own, st));
        }
        for (Component child : siblings) {
            flatten(child, st, out);
        }
    }

    /** 动画相位（0..1）：只有动态与流动会走时间，静止的两种恒为 0。 */
    private static float phase(Appearance appearance) {
        if (appearance == null
                || (appearance.gradient != Gradient.DYNAMIC && appearance.gradient != Gradient.FLOWING)) {
            return 0f;
        }
        return (System.currentTimeMillis() % CYCLE_MS) / (float) CYCLE_MS;
    }

    /**
     * 取某个进度 {@code u}（0..1，文字从头到尾）处的颜色。
     *
     * <ul>
     *   <li>{@code static}：整段文字铺一次渐变（{@code u} 直接作进度）；</li>
     *   <li>{@code dynamic}：<b>整段同一个颜色</b>，颜色随时间在节点之间循环缓动
     *       （进度用 {@code phase}，与「小骑士三四」一致）；</li>
     *   <li>{@code flowing}：把同一份渐变按时间平移（{@code u + phase}），于是颜色"从前往后流"。</li>
     * </ul>
     *
     * @param phase 时间相位（0..1），由 {@link #phase(Appearance)} 给
     */
    public static int colorAt(Appearance appearance, float u, float phase) {
        if (appearance == null || appearance.gradient == null || appearance.gradient == Gradient.NONE) {
            return appearance != null && appearance.single >= 0 ? appearance.single : DEFAULT_COLOR;
        }
        boolean rainbow = appearance.rainbow;
        return switch (appearance.gradient) {
            case STATIC -> rainbow ? rainbowAt(u) : paletteAt(appearance.colors, u, false);
            case DYNAMIC -> rainbow ? rainbowAt(phase) : paletteAt(appearance.colors, phase, true);
            case FLOWING -> rainbow ? rainbowAt(u + phase) : paletteAt(appearance.colors, u + phase, true);
            case NONE -> DEFAULT_COLOR;
        };
    }

    /** 彩虹流动光：按色相取色（{@code t} 绕一圈回到起点）。 */
    private static int rainbowAt(float t) {
        float hue = t - (float) Math.floor(t);
        return java.awt.Color.HSBtoRGB(hue, 0.85f, 1.0f) & 0xFFFFFF;
    }

    /**
     * 沿颜色节点插值。
     *
     * @param wrap {@code true} = 首尾相接（动态 / 流动，绕一圈回到第一个色不会"跳"）；
     *             {@code false} = 从第一个色铺到最后一个色（静态）
     */
    private static int paletteAt(List<Integer> colors, float t, boolean wrap) {
        if (colors == null || colors.isEmpty()) {
            return DEFAULT_COLOR;
        }
        if (colors.size() == 1) {
            return colors.get(0) & 0xFFFFFF;
        }
        float pos;
        if (wrap) {
            float f = t - (float) Math.floor(t);
            pos = f * colors.size();
        } else {
            float f = Math.max(0f, Math.min(1f, t));
            pos = f * (colors.size() - 1);
        }
        int i0 = (int) Math.floor(pos);
        if (i0 < 0) {
            i0 = 0;
        }
        if (i0 > colors.size() - 1) {
            i0 = colors.size() - 1;
        }
        int i1 = wrap ? (i0 + 1) % colors.size() : Math.min(i0 + 1, colors.size() - 1);
        return lerp(colors.get(i0), colors.get(i1), pos - i0);
    }

    // ==================== 组显示（前缀 + 中间段 + 后缀） ====================

    /**
     * 名字段（中间那段文字）：用 name 段的样式作覆盖。
     *
     * <p><b>这里永远不加乱码</b>：乱码对 name 段不生效（第 233 项 ID-5）。</p>
     */
    public static Component renderName(String name, IdStyle style) {
        Component base = Component.literal(name == null ? "" : name);
        return style == null ? base : applyOverride(base, style.forPart(NAME), false);
    }

    /** 前缀 / 后缀那一段（乱码在这两段照旧生效）。 */
    private static Component renderPart(String part, IdStyle style) {
        return applyOverride(style.textComponent(part), style.forPart(part), !NAME.equals(part));
    }

    /**
     * 用户 2026/10/3：<b>只渲染 ID 本身</b>（不带前缀与后缀），但 ID 自己的样式照常覆盖。
     *
     * <p>给"对局进行时准星上的观察 ID"用：局内互相观察时"前缀 + ID + 后缀"那一串太长，
     * 所以那段时间只显示 ID；样式（颜色 / 渐变 / 粗体·斜体·下划线·删除线，乱码对 ID 段不生效）
     * 与 {@link #decorate} 里那一段完全一致（同一条 {@code applyOverride} 路径）。
     * 局外（大厅 / 结算）与其余四处（Tab / 记分板 / 名牌 / 聊天栏）仍然走 {@link #decorate}。</p>
     */
    public static MutableComponent decorateNameOnly(Component base, IdStyle style) {
        Component text = base == null ? Component.empty() : base;
        MutableComponent out = Component.empty();
        if (style == null) {
            return out.append(text.copy());
        }
        return out.append(applyOverride(text, style.forPart(NAME), false));
    }

    /**
     * 第 217 项（用户 10/1）：前缀 + <b>原样的中间段</b> + 后缀。
     *
     * <p>中间段由调用方给（例如宿主的显示名，自带名片前缀与颜色），我们只补 ID 前后缀。
     * 第 249 项起，前缀/后缀是<b>原版文本组件 JSON</b>，"中间段"与它们各自的样式都由
     * {@link #applyOverride} 处理：JSON 里写死的逐字符颜色 / 样式是基底，{@code color} /
     * {@code gradient} / {@code style} 三样只作覆盖，清空覆盖就完好回到基底。</p>
     *
     * <p>第 243 项（用户 2026/10/2 实测）：宿主给的中间段可能<b>已经带过</b>前缀/后缀
     * （记分板的 {@code ownerName()} 就是已经被名牌那趟装饰过的），所以按"可见文字"判断一次，
     * 带过的不重复加——这正是当初「[最🐷之人] [最🐷之人] ID」那个重复的来源。</p>
     */
    public static MutableComponent decorate(Component base, IdStyle style) {
        Component text = base == null ? Component.empty() : base;
        MutableComponent out = Component.empty();
        if (style == null) {
            return out.append(text.copy());
        }
        String visible = text.getString();
        String prefixText = style.visibleTextOf(PREFIX);
        String suffixText = style.visibleTextOf(SUFFIX);
        boolean hasPrefix = !prefixText.isEmpty();
        boolean hasSuffix = !suffixText.isEmpty();
        boolean baseHasPrefix = hasPrefix && visible.startsWith(prefixText);
        boolean baseHasSuffix = hasSuffix && visible.endsWith(suffixText);
        // 名字太短、前后缀在 base 里叠在一起时只认前缀（否则会把同一段文字算两次）
        int total = visible.codePointCount(0, visible.length());
        if (baseHasPrefix && baseHasSuffix
                && prefixText.codePointCount(0, prefixText.length())
                        + suffixText.codePointCount(0, suffixText.length()) > total) {
            baseHasSuffix = false;
        }

        if (!baseHasPrefix && !baseHasSuffix) {
            // 老路（base 里没有我们自己的前缀/后缀）：整段都是"中间段"
            if (hasPrefix) {
                out.append(renderPart(PREFIX, style));
            }
            out.append(applyOverride(text, style.forPart(NAME), false));
            if (hasSuffix) {
                out.append(renderPart(SUFFIX, style));
            }
            return out;
        }

        // 第 266 项（用户 2026/10/2）：base <b>已经带着</b>前缀/后缀时（第 243 项那条去重的场景），
        // name 槽的覆盖只能套在**中间那一段**上。原先是对整个 base 套覆盖——于是 name 段的渐变
        // （比如玩家自己设的 {@code all rainbow}）会把 base 里那两个前缀一起逐字符改色，
        // 表现就是"榜一的粉色 [最🐷之人] 变成了彩虹色"，而且只有记分板那一处会这样
        // （记分板是五处里唯一 base 可能已经带过前缀的：见 PlayerIdScoreboardNameMixin 的说明）。
        int head = baseHasPrefix ? prefixText.codePointCount(0, prefixText.length()) : 0;
        int tail = baseHasSuffix ? suffixText.codePointCount(0, suffixText.length()) : 0;
        List<Piece> pieces = new ArrayList<>();
        flatten(text, Style.EMPTY, pieces);
        MutableComponent headPart = Component.empty();
        MutableComponent middlePart = Component.empty();
        MutableComponent tailPart = Component.empty();
        int cursor = 0;
        for (Piece piece : pieces) {
            String s = piece.text();
            int end = cursor + s.codePointCount(0, s.length());
            appendRange(headPart, s, piece.style(), cursor, end, 0, head);
            appendRange(middlePart, s, piece.style(), cursor, end, head, total - tail);
            appendRange(tailPart, s, piece.style(), cursor, end, total - tail, total);
            cursor = end;
        }
        if (!baseHasPrefix) {
            out.append(renderPart(PREFIX, style));
        }
        out.append(headPart);                                             // base 里已有的前缀：原样
        out.append(applyOverride(middlePart, style.forPart(NAME), false));
        out.append(tailPart);
        if (!baseHasSuffix) {
            out.append(renderPart(SUFFIX, style));
        }
        return out;
    }

    /**
     * 把一段文字里 {@code [from, to)} 这部分（按<b>码点</b>算的全局位置）追加到目标组件上。
     *
     * <p>第 266 项切"前缀 / 中间段 / 后缀"用：与这段没交集就什么都不做。</p>
     */
    private static void appendRange(MutableComponent target, String text, Style style,
            int start, int end, int from, int to) {
        int lo = Math.max(start, from);
        int hi = Math.min(end, to);
        if (lo >= hi) {
            return;
        }
        String part = text.substring(text.offsetByCodePoints(0, lo - start), text.offsetByCodePoints(0, hi - start));
        if (!part.isEmpty()) {
            target.append(Component.literal(part).withStyle(style));
        }
    }

    /** 前缀 + 名字（纯文字）+ 后缀：命令预览与调试用。 */
    public static Component decorate(String name, IdStyle style) {
        return decorate(Component.literal(name == null ? "" : name), style);
    }

    // ==================== 文本存取（第 249 项：原版 JSON） ====================

    /**
     * 组件 → <b>存储用 JSON</b>（与原版 {@code /title}、{@code /tellraw} 同一套文本组件格式）。
     *
     * <p>用 {@link RegistryAccess#EMPTY}：前缀 / 后缀这类文本用不上注册表
     * （只有 {@code nbt} 那类内容才要），无参重载在 1.21.1 里并不存在。</p>
     */
    public static String encodeText(Component text) {
        if (text == null || text.getString().isEmpty()) {
            return "";
        }
        try {
            String json = Component.Serializer.toJson(text, RegistryAccess.EMPTY);
            return json == null ? "" : json;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    /**
     * 看起来像不像原版文本组件 JSON（第一个非空白字符是 <code>{</code> / <code>[</code> / <code>"</code>）。
     *
     * <p>命令那头用它决定"该按 JSON 解析并可能报错"还是"整段当纯文字"——
     * 和原版 {@code /tellraw @a hello}（纯文本）与 {@code /tellraw @a {"text":…}}（JSON）同一口径。</p>
     */
    public static boolean looksLikeJson(String stored) {
        if (stored == null) {
            return false;
        }
        String s = stored.trim();
        if (s.isEmpty()) {
            return false;
        }
        char first = s.charAt(0);
        return first == '{' || first == '[' || first == '"';
    }

    /**
     * 原版文本组件 JSON → 组件；<b>解析不出来返回 {@code null}</b>（不抛异常）。
     *
     * <p>命令里用它区分"JSON 但要报错"与"纯文字"，渲染路径则用 {@link #decodeText} 的容错版本。</p>
     */
    public static Component parseComponentJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return Component.Serializer.fromJson(json.trim(), RegistryAccess.EMPTY);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * <b>存储文本 → 组件</b>（第 249 项）。
     *
     * <p>依次尝试：原版 JSON → 带 {@code §} / {@code &} 样式码的纯文本（旧存档与旧命令口径）
     * → 直接当纯文本。解析不出来<b>不报错</b>：当作纯文字显示，绝不因为一个坏 JSON 就渲染不出来。</p>
     */
    public static Component decodeText(String stored) {
        if (stored == null || stored.isEmpty()) {
            return Component.empty();
        }
        if (looksLikeJson(stored)) {
            Component parsed = parseComponentJson(stored);
            if (parsed != null) {
                return parsed;
            }
            // 坏 JSON：退回纯文本，别让渲染挂掉（命令那头会在写入前先报错）
        }
        return legacyInlineToComponent(stored);
    }

    /**
     * 纯文本 + 内联样式码 → 组件（<b>兼容路径</b>）。
     *
     * <p>支持 {@code §} 与 {@code &} 两种前缀：颜色码 {@code 0-9a-f}、样式码
     * {@code l}(粗) {@code o}(斜) {@code n}(下划线) {@code m}(删除线) {@code k}(乱码) {@code r}(复位)。
     * 样式码本身<b>不出现在文字里</b>，不认识的码按普通字符处理。</p>
     *
     * <p>第 233 项那个"样式码让渲染下标越界"的坑，换成组件之后天然没有了
     * （每个码只改后续 run 的 Style，不再有"逐 char 对齐的样式表"）。</p>
     */
    public static Component legacyInlineToComponent(String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        Style style = Style.EMPTY;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c != '\u00A7' && c != '&') || i + 1 >= text.length()) {
                run.append(c);
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            Style next;
            Integer rgb = codeToRgb(code);
            if (rgb != null) {
                next = style.withColor(rgb);
            } else {
                next = switch (code) {
                    case 'l' -> style.withBold(true);
                    case 'o' -> style.withItalic(true);
                    case 'n' -> style.withUnderlined(true);
                    case 'm' -> style.withStrikethrough(true);
                    case 'k' -> style.withObfuscated(true);
                    case 'r' -> Style.EMPTY;
                    default -> null;                 // 不认识的码：当普通字符
                };
            }
            if (next == null) {
                run.append(c);
                continue;
            }
            if (!run.isEmpty()) {
                out.append(Component.literal(run.toString()).withStyle(style));
                run.setLength(0);
            }
            style = next;
            i++;
        }
        if (!run.isEmpty()) {
            out.append(Component.literal(run.toString()).withStyle(style));
        }
        return out;
    }

    /**
     * 第 276 项（用户 2026/10/2）：把<b>没有写颜色的那部分</b>补上队伍色。
     *
     * <p><b>为什么需要</b>：队伍的前后缀在原版里<b>不一定自己带颜色</b>——没写颜色的部分是靠"队伍色"
     * 渲染出来的（整条显示名都会被队伍色兜底）。而 {@code /mzrl:id … team} 是把队伍组件<b>原样搬进</b>
     * 我们的 JSON 里、然后把队伍删掉，兜底的那层就没了 ⇒ 原来"因队伍色而变成某种颜色"的前后缀，
     * 继承之后变成默认的白.</p>
     *
     * <p><b>怎么做</b>：按"父子继承后的实际样式"把组件摊成若干段（复用 {@link #flatten}），
     * <b>只给没颜色的段</b>上队伍色；已经有颜色的段（包括队伍前缀里"每个字各自一个颜色"那种）
     * 一律保留。每段都自己写了颜色时<b>原样返回</b>，连组件结构都不动。</p>
     *
     * @param text 队伍的前缀 / 后缀组件
     * @param rgb  队伍色（{@code 0xRRGGBB}）；{@code null} 表示队伍没设颜色，直接原样返回
     */
    public static Component applyTeamColor(Component text, Integer rgb) {
        if (text == null || rgb == null) {
            return text;
        }
        List<Piece> pieces = new ArrayList<>();
        flatten(text, Style.EMPTY, pieces);
        boolean missing = false;
        for (Piece p : pieces) {
            if (p.style().getColor() == null) {
                missing = true;
                break;
            }
        }
        if (!missing) {
            return text;                      // 每一段都自己写了颜色：一个字都不改
        }
        MutableComponent out = Component.empty();
        for (Piece p : pieces) {
            Style st = p.style();
            if (st.getColor() == null) {
                st = st.withColor(rgb);       // 只有这段没颜色，才补队伍色
            }
            out.append(Component.literal(p.text()).withStyle(st));
        }
        return out;
    }

    /**
     * 按<b>可见字符数</b>截断组件（第 249 项：{@code set} 现在收 JSON，长度也得按可见字算）。
     *
     * <p>逐 run 截，样式保留；不超长时<b>原样返回</b>（连组件结构都不动）。</p>
     */
    public static Component clampText(Component text, int max) {
        Component c = text == null ? Component.empty() : text;
        if (max <= 0) {
            return Component.empty();
        }
        List<Piece> pieces = new ArrayList<>();
        flatten(c, Style.EMPTY, pieces);
        int total = 0;
        for (Piece p : pieces) {
            total += p.text().codePointCount(0, p.text().length());
        }
        if (total <= max) {
            return c;
        }
        MutableComponent out = Component.empty();
        int left = max;
        for (Piece p : pieces) {
            if (left <= 0) {
                break;
            }
            String t = p.text();
            int n = t.codePointCount(0, t.length());
            if (n <= left) {
                out.append(Component.literal(t).withStyle(p.style()));
            } else {
                out.append(Component.literal(t.substring(0, t.offsetByCodePoints(0, left)))
                        .withStyle(p.style()));
            }
            left -= Math.min(n, left);
        }
        return out;
    }

    private static Integer codeToRgb(char code) {
        int index = "0123456789abcdef".indexOf(code);
        if (index < 0) {
            return null;
        }
        ChatFormatting formatting = ChatFormatting.getById(index);
        return formatting == null || formatting.getColor() == null ? 0xFFFFFF : formatting.getColor();
    }

    public static int lerp(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** {@code #RRGGBB} / {@code RRGGBB} → RGB；不合法返回 -1。 */
    public static int parseColor(String text) {
        if (text == null) {
            return -1;
        }
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (hex.length() != 6) {
            return -1;
        }
        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** {@code #RRGGBB} 形式。 */
    public static String toHex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** 全部设置过的玩家（列表/调试用）。 */
    public static Map<UUID, IdStyle> all() {
        load();
        return DATA;
    }
}
