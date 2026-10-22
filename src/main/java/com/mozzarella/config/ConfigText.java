package com.mozzarella.config;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mozzarella.MozzarellaMod;

import io.wifi.ConfigCompact.annotation.ConfigSync;

/**
 * 把配置项的<b>当前数值</b>填进本地化文本里——职业介绍不再写死数字。
 *
 * <p>写法：在 lang 文件里用 <code>${字段名}</code> 引用 {@link MozzarellaConfig} 的字段，例如</p>
 *
 * <pre>
 * "info.screen.roleid.bad_soyokokoda": "……并使自身高亮 ${badSoyokokodaShotHighlightSeconds} 秒。"
 * </pre>
 *
 * <p>渲染时（{@code RoleDescriptionMixin} 挂在宿主 {@code SRERole#getDescription} 上）会把它换成
 * 那一刻的真实数值。管理员把高亮改成 5 秒，职业介绍里立刻就写着 5 秒，不用改 lang、不用重启。</p>
 *
 * <h3>三条硬规矩</h3>
 * <ol>
 *   <li><b>只认 {@link ConfigSync} 字段</b>。没标同步的字段客户端读到的是<b>他自己那份本地配置</b>，
 *       服务器上是多少他根本不知道——那种数字写进介绍里只会骗人。碰到就原样留着
 *       <code>${…}</code> 并记一条 WARN，宁可露馅也不显示错的数。</li>
 *   <li><b>两种运算：除法与加法</b>。
 *       <ul>
 *         <li>除法 <code>${字段名/N}</code>，专门用来换单位——配置项存的是 tick，文案里要写秒，
 *             就写 <code>${judasBayonetChargeBonusTicks/20}</code>（10 tick → <code>0.5</code>）；
 *             结果按需要保留小数并去掉末尾的零：20/20 印成 <code>1</code> 而不是 <code>1.0</code>。</li>
 *         <li>加法 <code>${sum:字段A+字段B}</code>，渲染时把两个 {@link ConfigSync} 数值当场相加
 *             （外卖员取货单的每单增量 = 普通增量 + 取货额外，就写
 *             <code>${sum:meituanOrderPerOrderSeconds+meituanPickupExtraPerOrderSeconds}</code> →
 *             默认印成 <code>20</code>，改配置自动跟随，不出现 "10+10" 的字样）。</li>
 *       </ul>
 *       除此之外不算任何式子，更复杂的组合得自己在文案里绕开。</li>
 *   <li><b>中英两份 lang 要插同样的 token</b>。漏一边，那一边就永远停在旧数字上。</li>
 * </ol>
 *
 * <h3>布尔配置：直接印「是 / 否」</h3>
 * <p>布尔字段没有「除法」一说，直接把当前值印成<b>是</b>或<b>否</b>（本模组只有中文用户，
 * 不印 true/false）。写法不变：<code>${judasBlindEnabled}</code> → 「是 / 否」。</p>
 *
 * <h3>键位：显示玩家当前绑定的键（zh_cn.json 整理，文本优化期新增）</h3>
 * <p>文案里出现「右键 / 左键 / 潜行 / 技能键」这类描述时，可写成
 * <code>${key:use}</code> / <code>${key:attack}</code> / <code>${key:sneak}</code> /
 * <code>${key:ability}</code>，渲染时换成该键<b>此刻的绑定</b>（玩家改过键就显示新键）。
 * 已注册名字见 {@link #registerKeyName(String, Supplier)}；名字表由客户端启动时注册
 * （{@code MozzarellaClient}），服务端没有键位概念，遇到未注册的名字会原样留 marker 并记 WARN。</p>
 */
public final class ConfigText {

    /**
     * <code>${key:名字}</code>（键位标记）或 <code>${sum:字段A+字段B}</code>（两字段相加）
     * 或 <code>${字段名}</code> 或 <code>${字段名/除数}</code>。
     * 名字/字段名只允许字母数字下划线，避免把正常文本里的 $ 吃掉；除数只允许正整数。
     */
    private static final Pattern TOKEN = Pattern.compile(
            "\\$\\{key:([A-Za-z0-9_]+)\\}"
                    + "|\\$\\{snip:([A-Za-z0-9_]+)\\}"
                    + "|\\$\\{sum:([A-Za-z0-9_]+)\\+([A-Za-z0-9_]+)\\}"
                    + "|\\$\\{([A-Za-z0-9_]+)(?:/([0-9]+))?}");

    /** 字段名 → 字段。只收 {@link ConfigSync} 标过的公开实例字段。 */
    private static final Map<String, Field> SYNCED = new HashMap<>();

    /** 键位标记名 → 取当前绑定显示名（客户端注册；渲染时求值，改键即时生效）。 */
    private static final Map<String, Supplier<String>> KEY_NAMES = new HashMap<>();

    /**
     * 文本片段名 → 取当前该显示的整段文字（客户端注册）。
     *
     * <p>用途：让职业介绍这类<b>静态 lang 键</b>能随配置换段落
     * （例如二阶堂希罗的"判定等级"一变，既视感那一段就换成对应等级的说明）。
     * 回调返回的是<b>已经本地化好的整段文本</b>，原样拼进介绍里。</p>
     */
    private static final Map<String, Supplier<String>> SNIPPETS = new HashMap<>();

    /** 已经抱怨过的 token，同一个别刷屏。 */
    private static final Set<String> COMPLAINED = new HashSet<>();

    static {
        for (Field field : MozzarellaConfig.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !Modifier.isPublic(field.getModifiers())) {
                continue;
            }
            if (field.isAnnotationPresent(ConfigSync.class)) {
                SYNCED.put(field.getName(), field);
            }
        }
    }

    private ConfigText() {
    }

    /**
     * 注册一个键位标记名（如 {@code use}/{@code ability}），取显示名在渲染那一刻求值——
     * 玩家中途改键，下一次渲染就显示新键。
     *
     * @param name    lang 里 {@code ${key:名字}} 的名字
     * @param display 返回该键当前绑定显示名的回调（null 或不抛异常地失败即原样留 marker）
     */
    public static void registerKeyName(String name, Supplier<String> display) {
        if (name != null && display != null) {
            KEY_NAMES.put(name, display);
        }
    }

    /**
     * 注册一个文本片段（lang 里写 <code>${snip:名字}</code>）。
     *
     * @param name    片段名
     * @param content 返回当前该显示的整段文字（已本地化）
     */
    public static void registerSnippet(String name, Supplier<String> content) {
        if (name != null && content != null) {
            SNIPPETS.put(name, content);
        }
    }

    /** 这段文本里有没有要填的东西——没有就别浪费一次正则。 */
    public static boolean hasTokens(String text) {
        return text != null && text.indexOf("${") >= 0;
    }

    /**
     * 把 {@code text} 里的 <code>${字段名}</code> / <code>${sum:a+b}</code> / <code>${key:名字}</code>
     * 换成当前值。
     *
     * <p>没有 token、字段不存在、字段没同步、键位没注册——相应的那段原样返回，绝不抛异常：
     * 职业介绍是给人看的，宁可显示得难看，也不能因为一个字段名打错就崩掉整个界面。</p>
     */
    public static String fill(String text) {
        if (!hasTokens(text)) {
            return text;
        }
        MozzarellaConfig config = MozzarellaConfig.get();
        Matcher matcher = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value;
            if (matcher.group(1) != null) {
                value = resolveKeyName(matcher.group(1));
            } else if (matcher.group(2) != null) {
                value = resolveSnippet(matcher.group(2));
            } else if (matcher.group(3) != null) {
                value = sumValue(config, matcher.group(3), matcher.group(4));
            } else {
                value = valueOf(config, matcher.group(5), matcher.group(6));
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(
                    value != null ? value : matcher.group()));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * <code>${snip:名字}</code>：把注册好的文本片段原样拼进来（没注册则原样留 marker）。
     */
    private static String resolveSnippet(String name) {
        Supplier<String> supplier = SNIPPETS.get(name);
        if (supplier == null) {
            complain("snip:" + name, "没有注册名为 snip:" + name + " 的文本片段");
            return null;
        }
        try {
            return supplier.get();
        } catch (Exception e) {
            complain("snip:" + name, "文本片段 " + name + " 求值失败");
            return null;
        }
    }

    /**
     * <code>${sum:字段A+字段B}</code>：取两个 {@link ConfigSync} 数值字段的和（渲染时现算，
     * 改配置自动跟随）。任一字段缺失/非数字/未同步 → null（原样留 marker 并记 WARN）。
     */
    private static String sumValue(MozzarellaConfig config, String nameA, String nameB) {
        java.math.BigDecimal a = numericValue(config, nameA);
        java.math.BigDecimal b = numericValue(config, nameB);
        if (a == null || b == null) {
            return null;
        }
        return trimZeros(a.add(b));
    }

    /** 读一个 ConfigSync 数值字段为 BigDecimal；不是数值/取不到返回 null。 */
    private static java.math.BigDecimal numericValue(MozzarellaConfig config, String name) {
        Field field = SYNCED.get(name);
        if (field == null) {
            complain(name, hasField(name)
                    ? "该配置项没有标 @ConfigSync，客户端读到的会是本地值，不能写进职业介绍"
                    : "MozzarellaConfig 里没有这个字段");
            return null;
        }
        try {
            Object value = field.get(config);
            if (value instanceof Number number) {
                return new java.math.BigDecimal(number.toString());
            }
            complain(name, "不是数字，没法相加");
            return null;
        } catch (IllegalAccessException e) {
            complain(name, "读不出来：" + e);
            return null;
        }
    }

    /**
     * 取一个字段的当前值；不该取或取不到则返回 null（调用方原样留着 token）。
     *
     * @param divisor 换单位用的除数（token 里 {@code /} 后面那截），没写就是 null
     */
    private static String valueOf(MozzarellaConfig config, String name, String divisor) {
        Field field = SYNCED.get(name);
        if (field == null) {
            complain(name, hasField(name)
                    ? "该配置项没有标 @ConfigSync，客户端读到的会是本地值，不能写进职业介绍"
                    : "MozzarellaConfig 里没有这个字段");
            return null;
        }
        try {
            Object value = field.get(config);
            if (value instanceof Boolean bool) {
                // 布尔配置：本模组只有中文用户，直接印「是 / 否」（zh_cn.json 整理，用户裁定）。
                return bool ? "是" : "否";
            }
            if (divisor == null) {
                // 浮点配置项直接 String.valueOf 会印成 "2.0"，介绍页里很难看；
                // 去掉末尾的零，2.0 → "2"、2.5 → "2.5"。
                if (value instanceof Double || value instanceof Float) {
                    return trimZeros(new java.math.BigDecimal(value.toString()));
                }
                return String.valueOf(value);
            }
            if (!(value instanceof Number number)) {
                complain(name, "不是数字，没法换算单位");
                return null;
            }
            long by;
            try {
                by = Long.parseLong(divisor);
            } catch (NumberFormatException e) {
                return null;
            }
            if (by <= 0) {
                complain(name, "除数得是正整数");
                return null;
            }
            // 用 BigDecimal 而不是 double：10/20 要稳稳地印成 0.5，不能冒出 0.4999999。
            return trimZeros(new java.math.BigDecimal(number.toString())
                    .divide(java.math.BigDecimal.valueOf(by), 3, java.math.RoundingMode.HALF_UP));
        } catch (IllegalAccessException e) {
            complain(name, "读不出来：" + e);
            return null;
        }
    }

    /** 取一个键位标记的当前显示名；没注册/取不到返回 null（调用方原样留着 marker）。 */
    private static String resolveKeyName(String name) {
        Supplier<String> display = KEY_NAMES.get(name);
        if (display == null) {
            complain(name, "没有注册名为 key:" + name + " 的键位标记（见 MozzarellaClient 的注册表）");
            return null;
        }
        try {
            return display.get();
        } catch (Exception e) {
            complain(name, "取键位显示名失败：" + e);
            return null;
        }
    }

    private static boolean hasField(String name) {
        try {
            MozzarellaConfig.class.getDeclaredField(name);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    /** 去掉末尾的零：{@code 2.0 → "2"}、{@code 2.50 → "2.5"}。 */
    private static String trimZeros(java.math.BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static void complain(String name, String why) {
        if (COMPLAINED.add(name)) {
            MozzarellaMod.LOGGER.warn("[ConfigText] 文本里的 ${{}} 填不了：{}", name, why);
        }
    }
}
