package com.mozzarella.id;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.mozzarella.command.HexColorArgument;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ComponentArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

/**
 * {@code /mzrl:id <目标> <位置> <行为>}——管理员改某名玩家的 ID 外观（第 233 项整体重写）。
 *
 * <p>规范见 {@code docs/ID系统-重构需求.md}，用户 2026/10/1 定稿。三层严格分开，
 * <b>同一层内不混放不同性质的东西</b>（用户原话："不要和之前一样到处混一起"）：</p>
 *
 * <pre>
 * /mzrl:id &lt;目标&gt;                    ← 根与这一层都不带执行体，只打它就是"命令不完整"
 *   ├ prefix                          ← 有 set
 *   │   ├ set [&lt;文本&gt;]                不带文本 = 清空文字；文本是原版文本组件参数
 *   │   │                                （双引号字符串或 JSON，裸文本报错；第 249 项）
 *   │   ├ color [&lt;16进制&gt;]            不带颜色 = 清掉颜色（与渐变同一个槽位）
 *   │   ├ gradient [&lt;种类&gt; [颜色…|rainbow]]   不带 = 清掉渐变
 *   │   ├ style [bold|italic|underline|strikethrough|obfuscated]  不带 = 清掉该位置全部样式开关
 *   │   └ clear                       ← 文字 + 颜色 + 样式
 *   ├ name                            ← 与 prefix 同，但没有 set；乱码对它不生效
 *   ├ suffix                          ← 与 prefix 完全同构
 *   ├ all                             ← 同时写三个位置（没有 set）
 *   └ team                            ← 无子命令：继承队伍并删除原队伍
 * </pre>
 *
 * <p>要点：</p>
 * <ul>
 *   <li>整条命令要求 <b>OP 2 级</b>（第 233 项 ID-2），且 <b>{@code <目标>} 必填</b>（ID-1，
 *       没有"不填就改自己"那套了）；</li>
 *   <li><b>{@code set} 收原版文本组件参数</b>（第 249 项，用户 2026/10/2）：用的是
 *       {@link ComponentArgument}（{@code /title}、{@code /tellraw} 用的同一个），所以
 *       <b>要么是双引号字符串、要么是 JSON 文本</b>，{@code \} 转义与报错行为与原版完全一致——
 *       <b>裸文本（没有双引号）和原版一样解析失败</b>。它存下来的这份是<b>样式基底</b>，
 *       {@code color} / {@code gradient} / {@code style} 三样只作覆盖，清空覆盖就完好回到基底
 *       （见 {@link PlayerIdAppearance#applyOverride}）；</li>
 *   <li>{@code style} 是<b>切换式</b>：已有该样式再用一次 = 去掉；{@code all} 时以"三处是否都已经开着"为准，
 *       三处一起开或一起关；</li>
 *   <li><b>乱码对 name 段不生效</b>：{@code name style obfuscated} 直接拒绝并提示，
 *       {@code all style obfuscated} 只作用于前缀与后缀；<b>删除线（第 274 项）没有这条特例</b>，
 *       三处位置都能开关；</li>
 *   <li>{@code team}（第 249 项口径修正 + 第 276 项）：前后缀<b>原样</b>搬队伍的组件（队伍前缀可能是
 *       每个字各自一个颜色 / 样式，转成裸文本再重新上色就丢了）；<b>没写颜色的那部分补上队伍色</b>
 *       （原版是靠队伍色兜底的，队伍一删兜底就没了），队伍色再写给 <b>ID 段</b>——
 *       于是"前缀一种、后缀一种、ID 一种"；</li>
 *   <li>渐变颜色节点是<b>独立参数</b>（一个空格一个），最多 {@value #MAX_STOPS} 个，
 *       不用分隔符也不自己 split；只给一个颜色会报错（那不构成渐变）；</li>
 *   <li>{@code static} 不接受 {@code rainbow}（彩虹流动光只有 dynamic / flowing 有）。</li>
 * </ul>
 */
public final class PlayerIdCommands {

    private static final String PREFIX = PlayerIdAppearance.PREFIX;
    private static final String NAME = PlayerIdAppearance.NAME;
    private static final String SUFFIX = PlayerIdAppearance.SUFFIX;
    private static final String ALL = "all";

    private static final String STYLE_BOLD = "bold";
    private static final String STYLE_ITALIC = "italic";
    private static final String STYLE_UNDERLINE = "underline";
    /**
     * 第 274 项（用户 2026/10/2："style 样式新增删除线"）：与 bold / italic / underline 完全同款，
     * <b>不套 obfuscated 那套"对 name 段拒绝"的特殊处理</b>——删除线三处都能用。
     * 文案：不新增 lang 键（回执复用 {@code commands.mozzarella.id.updated} 那几条，
     * 摘要里只用符号 {@code §mS}，与既有 {@code §lB} / {@code §oI} / {@code §nU} 一个口径）。
     */
    private static final String STYLE_STRIKETHROUGH = "strikethrough";
    private static final String STYLE_OBFUSCATED = "obfuscated";

    private static final String KIND_STATIC = "static";
    private static final String KIND_DYNAMIC = "dynamic";
    private static final String KIND_FLOWING = "flowing";

    /** 渐变的颜色节点上限（每个节点都是一个独立参数；再多也没意义）。 */
    private static final int MAX_STOPS = 8;

    private static final List<String> ALL_PARTS = List.of(PREFIX, NAME, SUFFIX);

    private PlayerIdCommands() {
    }

    /**
     * 建树。
     *
     * @param buildContext 原版命令构建上下文（第 249 项）：{@code set} 用的是原版的文本组件参数
     *                     {@link ComponentArgument#textComponent(CommandBuildContext)}，
     *                     和 {@code /title}、{@code /tellraw} 同一套解析，所以要把上下文递进来
     */
    public static LiteralArgumentBuilder<CommandSourceStack> build(String root,
            CommandBuildContext buildContext) {
        return Commands.literal(root)
                // 第 233 项 ID-2：整条命令要求管理员权限
                .requires(source -> source.hasPermission(2))
                // 第 233 项 ID-1：目标必填（没有"改自己"那套）；这一层也不带执行体
                .then(Commands.argument("target", EntityArgument.player())
                        .then(partNode(PREFIX, true, buildContext))
                        .then(partNode(NAME, false, buildContext))
                        .then(partNode(SUFFIX, true, buildContext))
                        .then(partNode(ALL, false, buildContext))
                        // team：没有子命令，直接继承队伍
                        .then(Commands.literal("team").executes(PlayerIdCommands::inheritTeam)));
    }

    /** 一个位置的全部行为（{@code withText} 决定有没有 {@code set}）。 */
    private static LiteralArgumentBuilder<CommandSourceStack> partNode(String part, boolean withText,
            CommandBuildContext buildContext) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(part);

        // clear：前缀/后缀 = 文字 + 颜色 + 样式；name = 只把样式恢复默认；all = 清空该玩家全部外观
        node.then(Commands.literal("clear").executes(ctx -> clear(ctx, part)));

        if (withText) {
            // set [<文本>]：不带文本 = 清空文字（第 218 项：不 trim，尾部空格等内容原样保留）
            // 第 249 项：带文本时用**原版的文本组件参数**——"双引号字符串"与"JSON 文本"两种写法都收，
            // `\` 转义与报错行为与 /title、/tellraw 完全一致；裸文本（没有双引号）会解析失败，和原版一样。
            node.then(Commands.literal("set")
                    .executes(ctx -> edit(ctx, style -> style.setText(part, "")))
                    .then(Commands.argument("text", ComponentArgument.textComponent(buildContext))
                            .executes(ctx -> setText(ctx, part))));
        }

        // color [<16进制>]：不带颜色 = 清掉颜色（颜色与渐变是同一个槽位，互相重置）
        node.then(Commands.literal("color")
                .executes(ctx -> edit(ctx, style -> applyTo(part, style,
                        PlayerIdAppearance.Appearance::clearColor)))
                .then(Commands.argument("hex", HexColorArgument.hexColor())
                        .executes(ctx -> setColor(ctx, part, HexColorArgument.get(ctx, "hex")))));

        node.then(gradientNode(part));

        // style [<样式名>]：不带 = 清掉该位置全部样式开关
        node.then(Commands.literal("style")
                .executes(ctx -> edit(ctx, style -> applyTo(part, style,
                        PlayerIdAppearance.Appearance::clearStyles)))
                .then(Commands.literal(STYLE_BOLD).executes(ctx -> toggleStyle(ctx, part, STYLE_BOLD)))
                .then(Commands.literal(STYLE_ITALIC).executes(ctx -> toggleStyle(ctx, part, STYLE_ITALIC)))
                .then(Commands.literal(STYLE_UNDERLINE).executes(ctx -> toggleStyle(ctx, part, STYLE_UNDERLINE)))
                // 第 274 项：删除线（切换式，三处位置都收；没有 obfuscated 那种 name 段特例）
                .then(Commands.literal(STYLE_STRIKETHROUGH)
                        .executes(ctx -> toggleStyle(ctx, part, STYLE_STRIKETHROUGH)))
                .then(Commands.literal(STYLE_OBFUSCATED)
                        .executes(ctx -> toggleStyle(ctx, part, STYLE_OBFUSCATED))));
        return node;
    }

    /** {@code gradient [<种类> [颜色…|rainbow]]}。 */
    private static LiteralArgumentBuilder<CommandSourceStack> gradientNode(String part) {
        // 不带种类 = 清掉渐变（"不带值 = 清空该项"）
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("gradient")
                .executes(ctx -> edit(ctx, style -> applyTo(part, style,
                        PlayerIdAppearance.Appearance::clearColor)));
        node.then(kindNode(part, KIND_STATIC));
        node.then(kindNode(part, KIND_DYNAMIC));
        node.then(kindNode(part, KIND_FLOWING));
        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> kindNode(String part, String kind) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(kind)
                // 第 233 项 ID-12：给了方式、没给颜色 —— **保留原来的渐变色，只把方式换掉**
                // （static / dynamic / flowing 本身是互斥槽位）；该位置还没有渐变内容时才报错。
                // 注意：这推翻了早先"gradient <kind> 不带颜色 = 清空"的口径。
                .executes(ctx -> changeGradientKind(ctx, part, kind));

        boolean animated = KIND_DYNAMIC.equals(kind) || KIND_FLOWING.equals(kind);
        if (animated) {
            // 彩虹流动光：不给颜色，自动按色相循环（只有动态 / 流动有）
            node.then(Commands.literal("rainbow")
                    .executes(ctx -> applyGradient(ctx, part, kind, true, List.of())));
        } else {
            // 静态渐变不接受 rainbow：明说一句，比 brigadier 的"参数不正确"好用
            node.then(Commands.literal("rainbow").executes(ctx -> {
                ctx.getSource().sendFailure(
                        Component.translatable("commands.mozzarella.id.rainbow_static"));
                return 0;
            }));
        }
        // 颜色节点：c1 / c2 / … 一层嵌一层（每个都是独立参数，空格分隔）
        node.then(stopNode(part, kind, 1));
        return node;
    }

    /** 第 {@code index} 个颜色参数；后面还可以再跟下一个（最多 {@link #MAX_STOPS} 个）。 */
    private static ArgumentBuilder<CommandSourceStack, ?> stopNode(String part, String kind, int index) {
        ArgumentBuilder<CommandSourceStack, ?> node =
                Commands.argument("c" + index, HexColorArgument.hexColor())
                        .executes(ctx -> applyStops(ctx, part, kind, index));
        if (index < MAX_STOPS) {
            node.then(stopNode(part, kind, index + 1));
        }
        return node;
    }

    // ==================== 行为实现 ====================

    /**
     * 第 233 项 ID-12：{@code gradient <方式>}（给了方式、没给颜色）。
     *
     * <p>该位置已经有渐变内容（显式颜色节点，或彩虹流动光）→ <b>保留内容、只换方式</b>
     * （static / dynamic / flowing 是互斥槽位，所以从 static 换到 dynamic 时颜色要留着）；
     * 该位置还没有渐变内容 → <b>报错</b>并把原来的东西原样留着（既不清空、也不报"至少要两个颜色"）。</p>
     *
     * <p>{@code all} 时**整条命令原子**：三个位置里只要有一个没有渐变内容就整体失败，不做半截修改。</p>
     */
    private static int changeGradientKind(CommandContext<CommandSourceStack> ctx, String part, String kind)
            throws CommandSyntaxException {
        ServerPlayer target = targetOf(ctx);
        PlayerIdAppearance.IdStyle style = PlayerIdAppearance.styleForEdit(target);
        for (String p : partsOf(part)) {
            if (!style.forPart(p).hasGradientContent()) {
                ctx.getSource().sendFailure(
                        Component.translatable("commands.mozzarella.id.gradient_need_colors"));
                return 0;
            }
        }
        PlayerIdAppearance.Gradient gradient = PlayerIdAppearance.Gradient.byId(kind);
        return edit(ctx, s -> {
            for (String p : partsOf(part)) {
                s.forPart(p).changeGradientKind(gradient);
            }
        });
    }

    /**
     * {@code set <文本>}（第 249 项，用户 2026/10/2 二次口径）。
     *
     * <p>文本由原版的 {@link ComponentArgument} 解析（{@code /title}、{@code /tellraw} 用的就是它）：
     * <b>要么是双引号字符串、要么是 JSON 文本</b>，{@code \} 转义与报错行为与原版完全一致——
     * 裸文本（没有双引号）<b>和原版一样解析失败</b>，我们不再做任何"失败就当纯文字"的回退。</p>
     *
     * <p>拿到组件后按<b>可见字符数</b>截到 {@link PlayerIdAppearance#MAX_LEN}，
     * 再规范化成组件 JSON 存进配置 / 同步给客户端。</p>
     */
    private static int setText(CommandContext<CommandSourceStack> ctx, String part)
            throws CommandSyntaxException {
        // 解析失败会由原版抛 CommandSyntaxException（argument.component.invalid），这里不用自己判
        Component parsed = ComponentArgument.getComponent(ctx, "text");
        if (!NAME.equals(part)) {
            parsed = PlayerIdAppearance.clampText(parsed, PlayerIdAppearance.MAX_LEN);
        }
        String stored = PlayerIdAppearance.encodeText(parsed);
        if (stored.isEmpty() && !parsed.getString().isEmpty()) {
            // 兜底：理论上到不了（能解析出来的组件必然能再序列化回去）。这只是"存盘这一侧"的保险，
            // 与输入解析无关——输入不合原版口径的话，早在 ComponentArgument 那一步就报错了。
            stored = PlayerIdAppearance.encodeText(Component.literal(parsed.getString()));
        }
        final String json = stored;
        return edit(ctx, style -> style.setText(part, json));
    }

    private static int setColor(CommandContext<CommandSourceStack> ctx, String part, String raw)
            throws CommandSyntaxException {
        int rgb = PlayerIdAppearance.parseColor(raw);
        if (rgb < 0) {
            ctx.getSource().sendFailure(Component.translatable(
                    "commands.mozzarella.id.bad_color", String.valueOf(raw)));
            return 0;
        }
        return edit(ctx, style -> {
            for (String p : partsOf(part)) {
                style.forPart(p).setColor(rgb);
            }
        });
    }

    /** 读这次输入的 1..{@code count} 个颜色，写成一档渐变。 */
    private static int applyStops(CommandContext<CommandSourceStack> ctx, String part, String kind, int count)
            throws CommandSyntaxException {
        List<Integer> colors = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            String raw = arg(ctx, "c" + i);
            int rgb = PlayerIdAppearance.parseColor(raw);
            if (rgb < 0) {
                ctx.getSource().sendFailure(Component.translatable(
                        "commands.mozzarella.id.bad_color", String.valueOf(raw)));
                return 0;
            }
            colors.add(rgb);
        }
        if (colors.size() < 2) {
            // 只给一个颜色不构成渐变（用户口径：直接报错）
            ctx.getSource().sendFailure(
                    Component.translatable("commands.mozzarella.id.gradient_too_few"));
            return 0;
        }
        return applyGradient(ctx, part, kind, false, colors);
    }

    private static int applyGradient(CommandContext<CommandSourceStack> ctx, String part, String kind,
            boolean rainbow, List<Integer> colors) throws CommandSyntaxException {
        PlayerIdAppearance.Gradient gradient = PlayerIdAppearance.Gradient.byId(kind);
        return edit(ctx, style -> {
            for (String p : partsOf(part)) {
                style.forPart(p).setGradient(gradient, colors, rainbow);
            }
        });
    }

    /** 样式开关的切换（同一个再用一次 = 取消）。 */
    private static int toggleStyle(CommandContext<CommandSourceStack> ctx, String part, String flag)
            throws CommandSyntaxException {
        if (NAME.equals(part)) {
            // 2026/10/3（用户）：**ID 段一律不许换样式，只能染色**——和乱码同一条口径。
            // 理由是可分辨性：ID 一旦自己有粗体/斜体这类开关，就会把宿主那边"按身份给的样式"
            //（例如原版给旁观者在 Tab 里加的斜体）顶掉，旁观者就分不出来了。
            // （`all style X` 不走这里：它在下面按 skipsFlag 跳过 name 段，只改前后缀。）
            ctx.getSource().sendFailure(Component.translatable(obfuscatedFlag(flag)
                    ? "commands.mozzarella.id.obfuscated_name"
                    : "commands.mozzarella.id.style_name_color_only",
                    flagText(flag)));
            return 0;
        }
        return edit(ctx, style -> {
            List<String> parts = partsOf(part);
            boolean anyOn = false;
            for (String p : parts) {
                if (skipsFlag(p, flag)) {
                    continue;
                }
                anyOn |= flagOf(style.forPart(p), flag);
            }
            boolean target = !anyOn;
            for (String p : parts) {
                if (skipsFlag(p, flag)) {
                    continue;
                }
                setFlag(style.forPart(p), flag, target);
            }
        });
    }

    /**
     * 这个位置的这个开关要不要跳过。
     *
     * <p>2026/10/3（用户）：<b>name 段的全部样式开关都跳过</b>（原来只有乱码）——
     * ID 只能染色（颜色 / 渐变 / 彩虹），开关只作用于前缀与后缀。
     * 于是 {@code all style X} 也天然只改前后缀。</p>
     */
    private static boolean skipsFlag(String part, String flag) {
        return NAME.equals(part);
    }

    /** 是不是乱码这个开关（乱码有自己那句更贴切的提示）。 */
    private static boolean obfuscatedFlag(String flag) {
        return STYLE_OBFUSCATED.equals(flag);
    }

    /** 提示里显示给玩家的开关名（就是命令行里那个词本身）。 */
    private static String flagText(String flag) {
        return flag == null ? "" : flag;
    }

    private static boolean flagOf(PlayerIdAppearance.Appearance a, String flag) {
        return switch (flag) {
            case STYLE_BOLD -> a.bold;
            case STYLE_ITALIC -> a.italic;
            case STYLE_UNDERLINE -> a.underline;
            case STYLE_STRIKETHROUGH -> a.strikethrough;      // 第 274 项
            case STYLE_OBFUSCATED -> a.obfuscated;
            default -> false;
        };
    }

    private static void setFlag(PlayerIdAppearance.Appearance a, String flag, boolean value) {
        switch (flag) {
            case STYLE_BOLD -> a.bold = value;
            case STYLE_ITALIC -> a.italic = value;
            case STYLE_UNDERLINE -> a.underline = value;
            case STYLE_STRIKETHROUGH -> a.strikethrough = value;   // 第 274 项
            case STYLE_OBFUSCATED -> a.obfuscated = value;
            default -> { }
        }
    }

    private static int clear(CommandContext<CommandSourceStack> ctx, String part)
            throws CommandSyntaxException {
        ServerPlayer target = targetOf(ctx);
        if (ALL.equals(part)) {
            // 2026/10/3（用户）：清空之后要**视作没有值**——按 UUID 与名字一起删（UUID 会变，
            // 见 PlayerIdAppearance#remove(ServerPlayer)），这样宿主的队伍前缀/后缀/队伍色才显示得出来。
            PlayerIdAppearance.remove(target);
            PlayerIdAppearance.apply(target);
            String who = target.getGameProfile().getName();
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.mozzarella.id.cleared", who), false);
            return 1;
        }
        return edit(ctx, style -> {
            if (PREFIX.equals(part) || SUFFIX.equals(part)) {
                style.setText(part, "");
            }
            style.forPart(part).clearAll();
        });
    }

    /** 从当前队伍继承 color / prefix / suffix，并删除原队伍（沿用旧实现，只把配色写到三个位置）。 */
    private static int inheritTeam(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = targetOf(ctx);
        PlayerTeam team = target.getTeam();
        if (team == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.mozzarella.id.no_team"));
            return 0;
        }
        PlayerIdAppearance.IdStyle style = PlayerIdAppearance.styleForEdit(target);
        Component prefix = team.getPlayerPrefix();
        Component suffix = team.getPlayerSuffix();
        Integer color = team.getColor() == null ? null : team.getColor().getColor();
        // 第 249 项（用户 2026/10/2）：前后缀**原样搬**队伍的组件——队伍前缀可能是
        // "每个字各自一个颜色 / 样式"，先 getString() 再重新上色就丢了（这正是"从 team 继承样式
        // 与原本样式不完全一致"的来源）。现在存的本来就是组件 JSON，一格不差。
        // 第 276 项（用户 2026/10/2）：但"没写颜色"的那部分在原版是靠**队伍色**兜底渲染的，
        // 队伍一删兜底就没了（继承之后变成默认白）——所以搬之前先给没颜色的段补上队伍色。
        if (prefix != null && !prefix.getString().isEmpty()) {
            style.setText(PREFIX, PlayerIdAppearance.clampText(
                    PlayerIdAppearance.applyTeamColor(prefix, color), PlayerIdAppearance.MAX_LEN));
        }
        if (suffix != null && !suffix.getString().isEmpty()) {
            style.setText(SUFFIX, PlayerIdAppearance.clampText(
                    PlayerIdAppearance.applyTeamColor(suffix, color), PlayerIdAppearance.MAX_LEN));
        }
        // 队伍色直接写给 **ID 段**：ID 段的基底是玩家名（本身没颜色），队伍色当覆盖正好显示出来；
        // 前后缀各自留着自己的颜色（没写的上面已按队伍色补过）→ 于是"前缀一种、后缀一种、ID 一种"。
        if (color != null) {
            style.forPart(NAME).setColor(color & 0xFFFFFF);
        }
        String teamName = team.getName();
        var scoreboard = target.getServer().getScoreboard();
        scoreboard.removePlayerFromTeam(target.getScoreboardName(), team);
        if (team.getPlayers().isEmpty()) {
            scoreboard.removePlayerTeam(team);
        }
        PlayerIdAppearance.rememberName(target);              // 第 251 项
        PlayerIdAppearance.save();
        PlayerIdAppearance.apply(target);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.mozzarella.id.inherited",
                teamName, target.getGameProfile().getName()), true);
        return 1;
    }

    // ==================== 公共小工具 ====================

    /** 改完就存盘 + 广播 + 回执；改空了的条目直接删掉（不留空壳，UUID 与名字一起删）。 */
    private static int edit(CommandContext<CommandSourceStack> ctx,
            Consumer<PlayerIdAppearance.IdStyle> change) throws CommandSyntaxException {
        ServerPlayer target = targetOf(ctx);
        PlayerIdAppearance.IdStyle style = PlayerIdAppearance.styleForEdit(target);
        change.accept(style);
        // 第 251 项：顺手把玩家名记上（记分板那类"按名字取样式"的地方离线也要查得到）
        PlayerIdAppearance.rememberName(target);
        if (style.isEmpty()) {
            // 2026/10/3：同样按 UUID + 名字一起删——只删当前 UUID 的话，
            // "记录存在另一个 UUID 名下"时等于没删，显示层按名字兜底又把它查出来了
            PlayerIdAppearance.remove(target);
        } else {
            PlayerIdAppearance.save();
        }
        PlayerIdAppearance.apply(target);
        feedback(ctx.getSource(), target);
        return 1;
    }

    /** {@code all} = 三个位置一起写，其它就是它自己。 */
    private static List<String> partsOf(String part) {
        return ALL.equals(part) ? ALL_PARTS : List.of(part);
    }

    private static void applyTo(String part, PlayerIdAppearance.IdStyle style,
            Consumer<PlayerIdAppearance.Appearance> change) {
        for (String p : partsOf(part)) {
            change.accept(style.forPart(p));
        }
    }

    /**
     * {@code <目标>} 必填（第 233 项 ID-1），没有回退到执行者那套。
     *
     * <p>玩家刚好在解析与执行之间掉线时，{@code EntityArgument} 会抛
     * {@code CommandSyntaxException}——让它照常往外抛，游戏会显示原版那句本地化的
     * "找不到该玩家"，比我们自己造一条崩栈体面得多。</p>
     */
    private static ServerPlayer targetOf(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        return EntityArgument.getPlayer(ctx, "target");
    }

    private static String arg(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            return ctx.getArgument(name, String.class);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    // ==================== 回执 ====================

    /** 每次改完都回一条：谁 + 现在长什么样（真实渲染结果）+ 一行技术摘要。 */
    private static void feedback(CommandSourceStack source, ServerPlayer target) {
        String who = target.getGameProfile().getName();
        // 2026/10/3：把名字一起给过去——按 UUID 查不到时按名字兜底（UUID 会随离线/正版变化）
        PlayerIdAppearance.IdStyle style = PlayerIdAppearance.of(target.getUUID(), who);
        if (style == null || style.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.mozzarella.id.current_none", who)
                    .withStyle(ChatFormatting.GRAY), false);
            return;
        }
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.id.updated", who), false);
        // 预览：前缀 + 名字 + 后缀（用真实渲染，动态 / 流动的颜色也看得见）
        source.sendSystemMessage(PlayerIdAppearance.decorate(who, style));
        source.sendSystemMessage(Component.literal(summary(style)).withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * 技术摘要：每个位置的颜色/渐变与开关。
     *
     * <p>只用命令字面量与符号（{@code prefix} / {@code static} / {@code #RRGGBB} / {@code §l} 这些），
     * 不写中文，所以不需要新的 lang 键；中文说明由上面那两条回执负责。</p>
     */
    private static String summary(PlayerIdAppearance.IdStyle style) {
        StringBuilder sb = new StringBuilder();
        for (String part : ALL_PARTS) {
            if (sb.length() > 0) {
                sb.append("§8 | ");
            }
            sb.append("§7").append(part).append(" §f").append(colorText(style.forPart(part)));
            sb.append(" §8").append(flagText(style.forPart(part)));
            if (PREFIX.equals(part) || SUFFIX.equals(part)) {
                // 第 249 项：存的是组件 JSON，摘要里显示**可见文字**（JSON 原样贴出来没法看）
                String visible = style.visibleTextOf(part);
                sb.append(" §7text§8=").append(visible.isEmpty() ? "—" : "§f" + visible);
            }
        }
        return sb.toString();
    }

    private static String colorText(PlayerIdAppearance.Appearance a) {
        if (a.gradient != PlayerIdAppearance.Gradient.NONE) {
            if (a.rainbow) {
                return "rainbow/" + a.gradient.id;
            }
            StringBuilder sb = new StringBuilder(a.gradient.id).append(" ");
            if (a.colors != null) {
                for (int i = 0; i < a.colors.size(); i++) {
                    if (i > 0) {
                        sb.append("§8→§f");
                    }
                    sb.append(PlayerIdAppearance.toHex(a.colors.get(i)));
                }
            }
            return sb.toString();
        }
        return a.single >= 0 ? PlayerIdAppearance.toHex(a.single) : "—";
    }

    private static String flagText(PlayerIdAppearance.Appearance a) {
        StringBuilder sb = new StringBuilder();
        if (a.bold) {
            sb.append("§lB");
        }
        if (a.italic) {
            sb.append("§oI");
        }
        if (a.underline) {
            sb.append("§nU");
        }
        // 第 274 项：删除线在摘要里的符号（§m 是原版删除线样式码，S = Strikethrough）
        if (a.strikethrough) {
            sb.append("§mS");
        }
        if (a.obfuscated) {
            sb.append("§kO");
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }
}
